//! Companion Link session: pairing, verification and the encrypted control
//! channel. Ported from `fake_atv.py`'s `CompanionSession`.

use std::sync::atomic::{AtomicBool, AtomicU8, Ordering};
use std::sync::Arc;

use ed25519_dalek::{Signer, SigningKey};
use rand::RngCore;
use tokio::io::AsyncWriteExt;
use tokio::net::tcp::OwnedWriteHalf;
use tokio::sync::Mutex;
use tracing::{debug, info, warn};
use x25519_dalek::{PublicKey as X25519PublicKey, StaticSecret};

use crate::crypto::{hkdf_expand, CompanionCipher};
use crate::delegate::{AtvDelegate, EventKind, TouchPhase, TrackpadMode};
use crate::error::{Error, Result};
use crate::identity::DeviceIdentity;
use crate::inspector::InspectorHub;
use crate::opack::{self, Value};
use crate::registry::{ActiveConnectionTracker, DeviceRegistry};
use crate::srp::SrpServer;
use crate::text_input::{self, TextFocusEvent};
use crate::tv_state;
use crate::tlv::{self, tags};
use crate::FrameType;

pub const SERVER_IDENTIFIER: &str = "5D797FD3-3538-427E-A47B-A32FC6CF3A6A";
pub const SERVER_PRIVATE_KEY: [u8; 32] = [0xaa; 32];
pub const DEVICE_MODEL: &str = "AppleTV14,1";
pub const MEDIA_CONTROL_VOLUME: u64 = tv_state::flags::VOLUME;

const SWIPE_MIN_DISTANCE: f64 = 150.0; // touchpad units; the surface is 1000x1000
const TAP_MAX_DISTANCE: f64 = 60.0; // below this a touch sequence counts as a tap

/// Fixed `altIRK` value from `fake_atv._pair_setup_m5`.
const ALT_IRK: [u8; 16] = [
    0x2d, 0x54, 0xe0, 0x7a, 0x88, 0x2a, 0x65, 0x6e, 0x11, 0xab, 0x82, 0x76, 0x2d, 0x27, 0x25, 0xc5,
];

pub type SharedWriter = Arc<Mutex<OwnedWriteHalf>>;

/// Decides whether a button event acts. An iPhone sends 1 (down) and 2 (up). An Apple Watch
/// sends 1 (down) and 0 (up), and its Digital Crown sends a single 0 for each step.
/// Direction buttons act on press, and the other buttons act on release or on a single pulse.
fn hid_fires(command: u64, state: u64, held: &mut Option<u64>) -> bool {
    let direction = (1..=4).contains(&command);
    match state {
        1 => {
            *held = Some(command);
            direction
        }
        2 => {
            *held = None;
            !direction
        }
        0 => {
            let released = held.take() == Some(command);
            !(direction && released)
        }
        _ => false,
    }
}

fn hid_command_name(command: u64) -> String {
    match command {
        1 => "up".into(),
        2 => "down".into(),
        3 => "left".into(),
        4 => "right".into(),
        5 => "menu".into(),
        6 => "select".into(),
        7 => "home".into(),
        8 => "volume_up".into(),
        9 => "volume_down".into(),
        10 => "siri".into(),
        11 => "screensaver".into(),
        12 => "sleep".into(),
        13 => "wake".into(),
        14 => "play_pause".into(),
        15 => "channel_up".into(),
        16 => "channel_down".into(),
        17 => "guide".into(),
        // iOS 26/27 repurposes the old PageUp/PageDown wire codes for the
        // Control Center remote's Mute and Power buttons.
        18 => "mute".into(),
        19 => "power".into(),
        other => format!("unknown:{other}"),
    }
}

/// One Companion connection's state machine.
pub struct CompanionSession {
    writer: SharedWriter,
    delegate: Arc<dyn AtvDelegate>,
    device_name: String,
    device_mac: [u8; 6],
    pin: u32,
    _mouse_mode: Arc<AtomicBool>,
    trackpad_mode: Arc<AtomicU8>,
    unique_id: Vec<u8>,
    private_key: [u8; 32],
    signing_key: SigningKey,
    auth_pub: [u8; 32],
    verify_private: StaticSecret,
    verify_pub: X25519PublicKey,
    cipher: Option<CompanionCipher>,
    verify_cipher: Option<CompanionCipher>,
    verify_client_pub: Option<[u8; 32]>,
    verified: bool,
    setup_proven: bool,
    pairings: Arc<Mutex<crate::pairing::PairingStore>>,
    current_identifier: Option<String>,
    srp: SrpServer,
    remote_session_id: u32,
    session_established: Arc<AtomicBool>,
    touch_origin: Option<(f64, f64)>,
    touch_last: Option<(f64, f64)>,
    touch_moved: bool,
    hid_held: Option<u64>,
    volume: f64,
    muted: bool,
    system_status: u64,
    /// 008: the phone registered for NowPlayingInfo, so it gets a push on each change.
    now_playing_interest: bool,
    display_power_on: bool,
    inspector: Arc<InspectorHub>,
    registry: Arc<Mutex<DeviceRegistry>>,
    active_tracker: Arc<Mutex<ActiveConnectionTracker>>,
    conn_id: u64,
    peer_ip: String,
    device_id: Option<String>,
    timeout_deadline: Arc<Mutex<Option<tokio::time::Instant>>>,
}

/// A client that does not pair or verify in this time is closed. The user needs time to type the PIN.
const UNVERIFIED_TIMEOUT: std::time::Duration = std::time::Duration::from_secs(300);
const WRITE_TIMEOUT: std::time::Duration = std::time::Duration::from_secs(10);

impl CompanionSession {
    #[expect(clippy::too_many_arguments, reason = "called in one place")]
    pub fn new(
        writer: SharedWriter,
        delegate: Arc<dyn AtvDelegate>,
        identity: &DeviceIdentity,
        pin: u32,
        mouse_mode: Arc<AtomicBool>,
        trackpad_mode: Arc<AtomicU8>,
        inspector: Arc<InspectorHub>,
        registry: Arc<Mutex<DeviceRegistry>>,
        active_tracker: Arc<Mutex<ActiveConnectionTracker>>,
        conn_id: u64,
        peer_ip: String,
        session_established: Arc<AtomicBool>,
        pairings: Arc<Mutex<crate::pairing::PairingStore>>,
    ) -> Self {
        let signing_key = SigningKey::from_bytes(&identity.private_key);
        let auth_pub = signing_key.verifying_key().to_bytes();
        let mut ephemeral = [0u8; 32];
        rand::thread_rng().fill_bytes(&mut ephemeral);
        let verify_private = StaticSecret::from(ephemeral);
        let verify_pub = X25519PublicKey::from(&verify_private);
        let remote_session_id: u32 = rand::random();
        let (initial_volume, initial_muted) = delegate.get_audio_state().unwrap_or((0.5, false));
        Self {
            writer,
            delegate,
            device_name: identity.name.clone(),
            device_mac: identity.mac_bytes,
            pin,
            _mouse_mode: mouse_mode,
            trackpad_mode,
            unique_id: identity.server_identifier.as_bytes().to_vec(),
            private_key: identity.private_key,
            signing_key,
            auth_pub,
            verify_private,
            verify_pub,
            cipher: None,
            verify_cipher: None,
            verify_client_pub: None,
            verified: false,
            setup_proven: false,
            pairings,
            current_identifier: None,
            srp: SrpServer::new(pin, &identity.private_key),
            remote_session_id,
            session_established,
            touch_origin: None,
            touch_last: None,
            touch_moved: false,
            hid_held: None,
            volume: initial_volume,
            muted: initial_muted,
            system_status: 3, // Awake
            now_playing_interest: false,
            display_power_on: true,
            inspector,
            registry,
            active_tracker,
            conn_id,
            peer_ip,
            device_id: None,
            timeout_deadline: Arc::new(Mutex::new(Some(
                tokio::time::Instant::now() + UNVERIFIED_TIMEOUT,
            ))),
        }
    }

    pub fn is_established(&self) -> bool {
        self.session_established.load(Ordering::SeqCst)
    }

    pub fn is_verified(&self) -> bool {
        self.verified
    }

    pub fn timeout_deadline(&self) -> Arc<Mutex<Option<tokio::time::Instant>>> {
        self.timeout_deadline.clone()
    }

    pub fn device_id(&self) -> Option<String> {
        self.device_id.clone()
    }

    async fn write_raw(&self, bytes: &[u8]) -> Result<()> {
        let mut writer = self.writer.lock().await;
        let write = async {
            writer.write_all(bytes).await?;
            writer.flush().await
        };
        // A phone that stops reading must not stop its session forever.
        tokio::time::timeout(WRITE_TIMEOUT, write)
            .await
            .map_err(|_| Error::Protocol("the peer does not read".into()))??;
        Ok(())
    }

    async fn send_frame(&self, frame_type: FrameType, payload: &[u8]) -> Result<()> {
        let mut out = Vec::with_capacity(4 + payload.len());
        out.push(frame_type as u8);
        out.extend_from_slice(&(payload.len() as u32).to_be_bytes()[1..]);
        out.extend_from_slice(payload);
        self.write_raw(&out).await
    }

    async fn send_opack(&self, frame_type: FrameType, data: &Value) -> Result<()> {
        let payload = opack::pack(data);
        debug!(">> {:?} {}", frame_type, data);
        self.send_frame(frame_type, &payload).await
    }

    async fn send_encrypted_opack(&mut self, data: &Value) -> Result<()> {
        let cipher = self
            .cipher
            .as_mut()
            .ok_or_else(|| Error::Protocol("encryption is not enabled".into()))?;
        let plain = opack::pack(data);
        let mut header = Vec::with_capacity(4);
        header.push(FrameType::EOpack as u8);
        header.extend_from_slice(&((plain.len() + 16) as u32).to_be_bytes()[1..]);
        let encrypted = cipher.encrypt(&plain, Some(&header), None)?;
        debug!(">> E_OPACK {}", data);
        let mut out = header;
        out.extend_from_slice(&encrypted);
        self.write_raw(&out).await
    }

    async fn send_response(
        &mut self,
        xid: Option<u64>,
        content: Option<Value>,
        result_type: u64,
    ) -> Result<()> {
        let mut response = vec![
            Value::kv("_c", content.unwrap_or(Value::dict(vec![]))),
            Value::kv("_rT", Value::Int(result_type)),
            Value::kv("_t", Value::Int(3)),
        ];
        if let Some(identifier) = &self.current_identifier {
            response.push(Value::kv("_i", Value::str(identifier)));
        }
        if let Some(xid) = xid {
            response.push(Value::kv("_x", Value::Int(xid)));
        }
        self.send_encrypted_opack(&Value::Dict(response)).await
    }

    async fn send_event(
        &mut self,
        identifier: &str,
        xid: Option<u64>,
        content: Option<Value>,
    ) -> Result<()> {
        let mut event = vec![
            Value::kv("_i", Value::str(identifier)),
            Value::kv("_t", Value::Int(1)),
            Value::kv("_c", content.unwrap_or(Value::dict(vec![]))),
        ];
        if let Some(xid) = xid {
            event.push(Value::kv("_x", Value::Int(xid)));
        }
        self.send_encrypted_opack(&Value::Dict(event)).await
    }

    /// Tell the iPhone that a TV text field gained or lost focus.
    pub async fn push_text_focus(&mut self, event: TextFocusEvent) -> Result<()> {
        if self.cipher.is_none() || !self.is_established() {
            return Ok(());
        }
        match event {
            TextFocusEvent::Started => {
                if let Some(archive) = text_input::current_archive() {
                    self.send_event(
                        "_tiStarted",
                        None,
                        Some(Value::dict(vec![
                            Value::kv("_tiV", Value::Int(1)),
                            Value::kv("_tiD", Value::Bytes(archive)),
                        ])),
                    )
                    .await?;
                }
            }
            TextFocusEvent::Stopped => {
                self.send_event("_tiStopped", None, None).await?;
            }
        }
        Ok(())
    }

    /// Advertise volume support using both modern and legacy wire formats.
    async fn send_media_capabilities(&mut self, xid: Option<u64>) -> Result<()> {
        self.send_event(
            "MediaControlStatus",
            xid,
            Some(Value::dict(vec![Value::kv(
                "MediaControlFlags",
                Value::Int(tv_state::media_flags()),
            )])),
        )
        .await?;
        self.send_event(
            "_iMC",
            xid,
            Some(Value::dict(vec![Value::kv(
                "_mcF",
                Value::Int(tv_state::media_flags()),
            )])),
        )
        .await?;
        self.delegate
            .on_event(EventKind::Capabilities, "volume,mute,power");
        Ok(())
    }

    /// Re-publish the volume capability flag after a state change so iOS
    /// refreshes its volume HUD (it issues GetVolume in response).
    pub async fn push_media_state(&mut self, xid: Option<u64>) -> Result<()> {
        self.send_event(
            "MediaControlStatus",
            xid,
            Some(Value::dict(vec![Value::kv(
                "MediaControlFlags",
                Value::Int(tv_state::media_flags()),
            )])),
        )
        .await?;
        self.send_event(
            "_iMC",
            xid,
            Some(Value::dict(vec![Value::kv(
                "_mcF",
                Value::Int(tv_state::media_flags()),
            )])),
        )
        .await
    }

    /// 008: the now playing card, as an archive of TVRCNowPlayingInfo in `NowPlayingInfoKey`.
    pub async fn push_now_playing(&mut self) -> Result<()> {
        if !self.now_playing_interest {
            return Ok(());
        }
        let now = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map(|d| d.as_secs_f64())
            .unwrap_or(0.0);
        let np = crate::now_playing::current();
        let archive = crate::now_playing::archive(np.as_ref(), now);
        self.send_event(
            "NowPlayingInfo",
            None,
            Some(Value::dict(vec![Value::kv("NowPlayingInfoKey", Value::Bytes(archive))])),
        )
        .await
    }

    /// Publish current power state using both known Companion event names.
    async fn send_power_state(&mut self, xid: Option<u64>) -> Result<()> {
        let content = Value::dict(vec![Value::kv("state", Value::Int(self.system_status))]);
        self.send_event("SystemStatus", xid, Some(content.clone()))
            .await?;
        self.send_event("TVSystemStatus", xid, Some(content))
            .await?;
        Ok(())
    }

    pub async fn handle_frame(
        &mut self,
        frame_type: FrameType,
        payload: &[u8],
        header: &[u8],
    ) -> Result<()> {
        let mut payload = payload.to_vec();
        if frame_type == FrameType::EOpack {
            if !self.verified {
                return Err(Error::Protocol(
                    "control before authenticated pair-verify".into(),
                ));
            }
            match self.cipher.as_mut() {
                Some(cipher) => {
                    payload = cipher.decrypt(&payload, Some(header), None)?;
                }
                None => {
                    warn!("encrypted frame before verification");
                    return Ok(());
                }
            }
        }

        if payload.is_empty() {
            return Ok(());
        }

        let (data, remaining) = opack::unpack(&payload)?;
        if !remaining.is_empty() {
            warn!("trailing OPACK bytes: {:02x?}", remaining);
        }

        match frame_type {
            FrameType::PsStart | FrameType::PsNext | FrameType::PvStart | FrameType::PvNext => {
                self.handle_auth(frame_type, &data).await
            }
            FrameType::EOpack => {
                debug!("<< E_OPACK {}", data);
                self.handle_control(&data).await
            }
            other => {
                debug!("{:?} {}", other, data);
                Ok(())
            }
        }
    }

    async fn handle_auth(&mut self, frame_type: FrameType, data: &Value) -> Result<()> {
        let pairing_data = tlv::read(data.get("_pd").and_then(Value::as_bytes).unwrap_or(b""));
        if pairing_data
            .get(&tags::SEQ_NO)
            .is_some_and(|seq| seq.len() > 8)
        {
            return Err(Error::Protocol("invalid pairing sequence".into()));
        }
        let seq = pairing_data
            .get(&tags::SEQ_NO)
            .map(|v| {
                v.iter()
                    .enumerate()
                    .fold(0u64, |acc, (i, b)| acc | ((*b as u64) << (8 * i)))
            })
            .unwrap_or(0);
        info!("<< {:?} seq={}", frame_type, seq);

        match (frame_type, seq) {
            (FrameType::PsStart, 1) => self.pair_setup_m1().await,
            (FrameType::PsNext, 3) => self.pair_setup_m3(&pairing_data).await,
            (FrameType::PsNext, 5) => self.pair_setup_m5(&pairing_data).await,
            (FrameType::PvStart, 1) => self.pair_verify_m1(&pairing_data).await,
            (FrameType::PvNext, 3) => self.pair_verify_m3(&pairing_data).await,
            _ => {
                warn!("unsupported auth step: frame={:?} seq={}", frame_type, seq);
                Ok(())
            }
        }
    }

    async fn pair_setup_m1(&mut self) -> Result<()> {
        self.pairings.lock().await.begin_setup()?;
        self.setup_proven = false;
        self.srp = SrpServer::new(self.pin, &rand::random::<[u8; 32]>());
        self.delegate.on_event(EventKind::PairingRequested, "");
        let tlv_data = tlv::write(&[
            (tags::SEQ_NO, &[0x02]),
            (tags::SALT, self.srp.salt()),
            (tags::PUBLIC_KEY, &self.srp.public_key()),
            (27, &[0x01]),
        ]);
        info!("pairing requested");
        self.inspector.emit("auth", "{\"step\":\"pair_setup_m1\"}");
        self.send_opack(
            FrameType::PsNext,
            &Value::dict(vec![
                Value::kv("_pd", Value::Bytes(tlv_data)),
                Value::kv("_pwTy", Value::Int(1)),
            ]),
        )
        .await
    }

    async fn pair_setup_m3(
        &mut self,
        pairing_data: &std::collections::BTreeMap<u8, Vec<u8>>,
    ) -> Result<()> {
        let public_key = pairing_data
            .get(&tags::PUBLIC_KEY)
            .ok_or_else(|| Error::Protocol("missing client public key".into()))?;
        self.srp.process(public_key)?;
        let proof_ok = pairing_data
            .get(&tags::PROOF)
            .map(|p| self.srp.verify_proof(p))
            .unwrap_or(false);
        self.inspector.emit(
            "auth",
            &format!("{{\"step\":\"pair_setup_m3\",\"verified\":{proof_ok}}}"),
        );
        self.setup_proven = proof_ok;
        self.pairings.lock().await.finish_proof(proof_ok);
        let tlv_data = if proof_ok {
            tlv::write(&[
                (tags::SEQ_NO, &[0x04]),
                (tags::PROOF, &self.srp.key_proof_hash()?),
            ])
        } else {
            tlv::write(&[(tags::SEQ_NO, &[0x04]), (tags::ERROR, &[0x02])])
        };
        self.send_opack(
            FrameType::PsNext,
            &Value::dict(vec![Value::kv("_pd", Value::Bytes(tlv_data))]),
        )
        .await?;
        if !proof_ok {
            return Err(Error::Crypto("incorrect pairing PIN".into()));
        }
        Ok(())
    }

    async fn pair_setup_m5(
        &mut self,
        pairing_data: &std::collections::BTreeMap<u8, Vec<u8>>,
    ) -> Result<()> {
        if !self.setup_proven {
            return Err(Error::Protocol("pair-setup without valid SRP proof".into()));
        }
        let shared = self.srp.session_key()?.to_vec();
        let session_key = hkdf_expand(
            "Pair-Setup-Encrypt-Salt",
            "Pair-Setup-Encrypt-Info",
            &shared,
        );
        let mut chacha = CompanionCipher::new(&session_key, &session_key, 8)?;
        let encrypted = pairing_data
            .get(&tags::ENCRYPTED_DATA)
            .ok_or_else(|| Error::Protocol("missing encrypted data".into()))?;
        let decrypted = chacha.decrypt(encrypted, None, Some(b"PS-Msg05"))?;
        let client_tlv = tlv::read(&decrypted);
        let client_id = client_tlv
            .get(&tags::IDENTIFIER)
            .ok_or_else(|| Error::Protocol("missing controller identifier".into()))?;
        let client_key: [u8; 32] = client_tlv
            .get(&tags::PUBLIC_KEY)
            .and_then(|k| k.as_slice().try_into().ok())
            .ok_or_else(|| Error::Protocol("missing controller public key".into()))?;
        let client_x = hkdf_expand(
            "Pair-Setup-Controller-Sign-Salt",
            "Pair-Setup-Controller-Sign-Info",
            &shared,
        );
        let signed = [
            client_x.as_slice(),
            client_id.as_slice(),
            client_key.as_slice(),
        ]
        .concat();
        crate::pairing::verify_signature(
            &client_key,
            &signed,
            client_tlv
                .get(&tags::SIGNATURE)
                .map(Vec::as_slice)
                .unwrap_or_default(),
        )?;
        self.pairings.lock().await.insert(client_id, client_key)?;

        let accessory_x = hkdf_expand(
            "Pair-Setup-Accessory-Sign-Salt",
            "Pair-Setup-Accessory-Sign-Info",
            &shared,
        );
        let mut device_info = Vec::with_capacity(32 + self.unique_id.len() + 32);
        device_info.extend_from_slice(&accessory_x);
        device_info.extend_from_slice(&self.unique_id);
        device_info.extend_from_slice(&self.auth_pub);
        let signature = self.signing_key.sign(&device_info);

        let extra = Value::dict(vec![
            Value::kv("altIRK", Value::Bytes(ALT_IRK.to_vec())),
            Value::kv(
                "accountID",
                Value::str(&uuid::Uuid::new_v4().to_string().to_uppercase()),
            ),
            Value::kv("model", Value::str(DEVICE_MODEL)),
            Value::kv("wifiMAC", Value::Bytes(self.device_mac.to_vec())),
            Value::kv("name", Value::str(&self.device_name)),
            Value::kv("mac", Value::Bytes(self.device_mac.to_vec())),
        ]);
        let tlv_data = tlv::write(&[
            (tags::IDENTIFIER, &self.unique_id),
            (tags::PUBLIC_KEY, &self.auth_pub),
            (tags::SIGNATURE, &signature.to_bytes()),
            (17, &opack::pack(&extra)),
        ]);
        let mut chacha = CompanionCipher::new(&session_key, &session_key, 8)?;
        let encrypted = chacha.encrypt(&tlv_data, None, Some(b"PS-Msg06"))?;
        self.send_opack(
            FrameType::PsNext,
            &Value::dict(vec![Value::kv(
                "_pd",
                Value::Bytes(tlv::write(&[
                    (tags::SEQ_NO, &[0x06]),
                    (tags::ENCRYPTED_DATA, &encrypted),
                ])),
            )]),
        )
        .await?;
        info!("pairing complete");
        self.delegate.on_event(EventKind::Paired, "");
        self.inspector.emit("paired", "{}");
        // Fresh salt/verifier for the next pairing attempt.
        self.srp = SrpServer::new(self.pin, &self.private_key);
        Ok(())
    }

    async fn pair_verify_m1(
        &mut self,
        pairing_data: &std::collections::BTreeMap<u8, Vec<u8>>,
    ) -> Result<()> {
        self.verified = false;
        // A new key for each attempt: a repeated M1 and M3 must not give the same session keys again.
        self.verify_private = StaticSecret::from(rand::random::<[u8; 32]>());
        self.verify_pub = X25519PublicKey::from(&self.verify_private);
        let server_pub = self.verify_pub.to_bytes();
        let client_pub_bytes = pairing_data
            .get(&tags::PUBLIC_KEY)
            .ok_or_else(|| Error::Protocol("missing client public key".into()))?;
        let client_pub: [u8; 32] = client_pub_bytes
            .as_slice()
            .try_into()
            .map_err(|_| Error::Protocol("client public key must be 32 bytes".into()))?;
        let shared = self
            .verify_private
            .diffie_hellman(&X25519PublicKey::from(client_pub));
        if !shared.was_contributory() {
            return Err(Error::Crypto("invalid controller X25519 key".into()));
        }
        self.verify_client_pub = Some(client_pub);
        let session_key = hkdf_expand(
            "Pair-Verify-Encrypt-Salt",
            "Pair-Verify-Encrypt-Info",
            shared.as_bytes(),
        );

        let mut info = Vec::with_capacity(32 + self.unique_id.len() + 32);
        info.extend_from_slice(&server_pub);
        info.extend_from_slice(&self.unique_id);
        info.extend_from_slice(&client_pub);
        let signature = self.signing_key.sign(&info);

        let mut chacha = CompanionCipher::new(&session_key, &session_key, 8)?;
        let encrypted = chacha.encrypt(
            &tlv::write(&[
                (tags::IDENTIFIER, &self.unique_id),
                (tags::SIGNATURE, &signature.to_bytes()),
            ]),
            None,
            Some(b"PV-Msg02"),
        )?;

        self.verify_cipher = Some(chacha);
        self.cipher = Some(CompanionCipher::new(
            &hkdf_expand("", "ServerEncrypt-main", shared.as_bytes()),
            &hkdf_expand("", "ClientEncrypt-main", shared.as_bytes()),
            12,
        )?);

        self.inspector.emit("auth", "{\"step\":\"pair_verify_m1\"}");

        self.send_opack(
            FrameType::PvNext,
            &Value::dict(vec![Value::kv(
                "_pd",
                Value::Bytes(tlv::write(&[
                    (tags::SEQ_NO, &[0x02]),
                    (tags::PUBLIC_KEY, &server_pub),
                    (tags::ENCRYPTED_DATA, &encrypted),
                ])),
            )]),
        )
        .await
    }

    async fn pair_verify_m3(
        &mut self,
        data: &std::collections::BTreeMap<u8, Vec<u8>>,
    ) -> Result<()> {
        let encrypted = data
            .get(&tags::ENCRYPTED_DATA)
            .ok_or_else(|| Error::Protocol("missing pair-verify proof".into()))?;
        let cipher = self
            .verify_cipher
            .as_mut()
            .ok_or_else(|| Error::Protocol("pair-verify M3 before M1".into()))?;
        let plaintext = cipher.decrypt(encrypted, None, Some(b"PV-Msg03"))?;
        let proof = tlv::read(&plaintext);
        let client_id = proof
            .get(&tags::IDENTIFIER)
            .ok_or_else(|| Error::Protocol("missing paired identifier".into()))?;
        let client_key = self
            .pairings
            .lock()
            .await
            .key(client_id)
            .ok_or_else(|| Error::Protocol("controller is not paired".into()))?;
        let client_pub = self
            .verify_client_pub
            .ok_or_else(|| Error::Protocol("missing ephemeral key".into()))?;
        let signed = [
            client_pub.as_slice(),
            client_id.as_slice(),
            self.verify_pub.as_bytes(),
        ]
        .concat();
        crate::pairing::verify_signature(
            &client_key,
            &signed,
            proof
                .get(&tags::SIGNATURE)
                .map(Vec::as_slice)
                .unwrap_or_default(),
        )?;
        self.verified = true;
        self.verify_cipher = None;
        self.send_opack(
            FrameType::PvNext,
            &Value::dict(vec![Value::kv(
                "_pd",
                Value::Bytes(tlv::write(&[(tags::SEQ_NO, &[0x04])])),
            )]),
        )
        .await?;
        info!("verification complete, encrypted control channel enabled");
        self.delegate.on_event(EventKind::Verified, "");
        self.inspector.emit("verified", "{}");

        // Kick connections that do not send _sessionStart within 3.0s
        *self.timeout_deadline.lock().await =
            Some(tokio::time::Instant::now() + std::time::Duration::from_millis(3000));

        Ok(())
    }

    async fn handle_control(&mut self, data: &Value) -> Result<()> {
        // iOS 27 sends `_systemInfo` with the identifier in the `model` key
        // instead of `_i`; accept both so the `_systemInfo` arm below fires.
        let identifier = data
            .get("_i")
            .or_else(|| data.get("model"))
            .and_then(Value::as_str)
            .map(str::to_string);
        self.current_identifier = identifier.clone();
        let xid = data.get("_x").and_then(Value::as_int);
        // `_tiC` carries typed text, which may be a password: keep it out of event logs.
        if identifier.as_deref() != Some("_hidT") && identifier.as_deref() != Some("_tiC") {
            self.delegate
                .on_event(EventKind::ControlMessage, &data.to_string());
        }
        let content = data.get("_c").cloned().unwrap_or(Value::dict(vec![]));

        match identifier.as_deref() {
            Some("_sessionStart") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.inspector.session_started();
                let local_sid = content
                    .get("_sid")
                    .or_else(|| content.get("sid"))
                    .and_then(Value::as_int)
                    .unwrap_or_else(|| rand::random::<u32>() as u64);
                let remote_sid = self.remote_session_id;
                self.send_response(
                    xid,
                    Some(Value::dict(vec![Value::kv(
                        "_sid",
                        Value::Int(remote_sid as u64),
                    )])),
                    0,
                )
                .await?;
                info!("<< _sessionStart: session established (local_sid={local_sid}, remote_sid={remote_sid})");
                self.delegate.on_event(
                    EventKind::SessionStarted,
                    &format!(
                        "local={} remote={} combined={}",
                        local_sid,
                        remote_sid,
                        ((remote_sid as u64) << 32) | local_sid
                    ),
                );
                self.inspector.emit(
                    "session_started",
                    &format!("{{\"local_sid\":{local_sid},\"remote_sid\":{remote_sid}}}"),
                );
            }
            Some("TVRCSessionStart") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.inspector.session_started();
                let version = content
                    .get("ProtocolVersionKey")
                    .and_then(Value::as_str)
                    .unwrap_or("1.2")
                    .to_string();
                self.send_response(
                    xid,
                    Some(Value::dict(vec![Value::kv(
                        "ProtocolVersionKey",
                        Value::str(&version),
                    )])),
                    0,
                )
                .await?;
                // Current iOS versions make the volume/mute decision
                // immediately after session startup, so publish the flag
                // before subscriptions have necessarily arrived.
                self.send_media_capabilities(xid).await?;
                info!("<< TVRCSessionStart: remote ready (version={version})");
                self.delegate.on_event(EventKind::RemoteReady, "");
                self.inspector
                    .emit("remote_ready", &format!("{{\"version\":\"{version}\"}}"));
            }
            Some("_sessionStop") => {
                self.session_established.store(false, Ordering::SeqCst);
                self.inspector.session_stopped();
                self.send_response(xid, None, 0).await?;
                info!("<< _sessionStop: remote session closed");
                self.delegate
                    .on_event(EventKind::SessionStopped, &content.to_string());
                self.inspector.emit("session_stopped", "{}");
            }
            Some("_hidC") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.handle_hid_command(&content, xid).await?;
            }
            Some("_touchStart") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.send_response(
                    xid,
                    Some(Value::dict(vec![Value::kv("_i", Value::Int(1))])),
                    0,
                )
                .await?;
            }
            Some("_hidT") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.send_response(xid, None, 0).await?;
                self.handle_touch(&content);
            }
            Some("_touchStop") | Some("_touchMove") | Some("_tiStop") => {
                self.session_established.store(true, Ordering::SeqCst);
                *self.timeout_deadline.lock().await = None;
                self.send_response(xid, None, 0).await?;
            }
            Some("_interest") => {
                // _interest itself is an event and does not need a response.
                // A real Apple TV pushes the current state for each newly
                // registered event.
                if let Some(Value::Array(events)) = content.get("_regEvents") {
                    let names: Vec<String> = events
                        .iter()
                        .filter_map(|e| e.as_str().map(str::to_string))
                        .collect();
                    for event_name in names {
                        match event_name.as_str() {
                            "MediaControlStatus" => {
                                self.send_event(
                                    &event_name,
                                    xid,
                                    Some(Value::dict(vec![Value::kv(
                                        "MediaControlFlags",
                                        Value::Int(tv_state::media_flags()),
                                    )])),
                                )
                                .await?;
                            }
                            "NowPlayingInfo" => {
                                // 008: iOS reads the card only from this pushed event.
                                self.now_playing_interest = true;
                                self.push_now_playing().await?;
                            }
                            "SupportedActions" => {
                                self.send_event(
                                    &event_name,
                                    None,
                                    Some(Value::dict(vec![Value::kv("GuideSupportedKey", Value::Bool(false))])),
                                )
                                .await?;
                            }
                            "SystemStatus" | "TVSystemStatus" => {
                                self.send_event(
                                    &event_name,
                                    xid,
                                    Some(Value::dict(vec![Value::kv(
                                        "state",
                                        Value::Int(self.system_status),
                                    )])),
                                )
                                .await?;
                            }
                            _ => {}
                        }
                    }
                }
            }
            Some("FetchMediaControlStatus") => {
                self.send_response(
                    xid,
                    Some(Value::dict(vec![Value::kv(
                        "MediaControlFlags",
                        Value::Int(tv_state::media_flags()),
                    )])),
                    0,
                )
                .await?;
            }
            Some("FetchSiriRemoteInfo") | Some("FetchCurrentNowPlayingInfoEvent") => {
                self.send_response(xid, None, 0).await?;
            }
            Some("MediaControlCommand") | Some("_mcc") => {
                self.handle_media_control(&content, xid).await?;
            }
            Some("_tiStart") => {
                let reply = match text_input::current_archive() {
                    Some(archive) => Value::dict(vec![
                        Value::kv("_tiV", Value::Int(1)),
                        Value::kv("_tiD", Value::Bytes(archive)),
                    ]),
                    None => Value::dict(vec![Value::kv("_tiE", Value::Bool(false))]),
                };
                self.send_response(xid, Some(reply), 0).await?;
            }
            Some("_tiC") => {
                if let Some(operations) = content
                    .get("_tiD")
                    .and_then(Value::as_bytes)
                    .and_then(text_input::parse_operations)
                {
                    if operations.delete_backward > 0 {
                        self.delegate.on_event(
                            EventKind::TextDelete,
                            &operations.delete_backward.to_string(),
                        );
                    }
                    if let Some(text) = &operations.insert {
                        self.delegate.on_event(EventKind::TextInsert, text);
                    } else if let Some(text) = &operations.replace_all {
                        self.delegate.on_event(EventKind::TextReplace, text);
                    }
                } else {
                    warn!("could not decode _tiC payload");
                }
                if xid.is_some() && data.get("_t").and_then(Value::as_int) == Some(2) {
                    self.send_response(xid, None, 0).await?;
                }
            }
            Some("FetchLaunchableApplicationsEvent") => {
                // The apps of the TV (spec 006 US1): id = package name.
                let apps = tv_state::apps()
                    .into_iter()
                    .map(|a| Value::kv(&a.id, Value::str(&a.name)))
                    .collect();
                self.send_response(xid, Some(Value::dict(apps)), 2).await?;
            }
            Some("FetchAttentionState") => {
                self.send_response(
                    xid,
                    Some(Value::dict(vec![Value::kv(
                        "state",
                        Value::Int(self.system_status),
                    )])),
                    0,
                )
                .await?;
            }
            Some("_launchApp") => {
                let bundle_id = content
                    .get("_bundleID")
                    .and_then(Value::as_str)
                    .unwrap_or("")
                    .to_string();
                // Only an app from the list that the TV gave (spec 006 FR-002).
                if tv_state::is_launchable(&bundle_id) {
                    self.delegate.on_event(EventKind::LaunchApp, &bundle_id);
                } else {
                    warn!("refused _launchApp for an id that is not in the app list");
                }
                self.inspector
                    .emit("launch_app", &format!("{{\"bundle_id\":\"{bundle_id}\"}}"));
                self.send_response(xid, None, 0).await?;
            }
            Some("_systemInfo") | Some("SystemInfo") => {
                let ids_id = content.get("_idsID").and_then(Value::as_str);
                let pub_id = content.get("_pubID").and_then(Value::as_str);
                let name = content.get("name").and_then(Value::as_str).unwrap_or("");
                let model = content.get("model").and_then(Value::as_str).unwrap_or("");

                let primary_id = ids_id.or(pub_id).unwrap_or(&self.peer_ip);
                let alias_id = if ids_id.is_some() { pub_id } else { None };

                let (session_id, is_renewed) = {
                    let mut reg = self.registry.lock().await;
                    reg.get_or_register(primary_id, alias_id, name, model)
                };
                self.remote_session_id = session_id;
                self.device_id = Some(primary_id.to_string());

                {
                    let mut tracker = self.active_tracker.lock().await;
                    tracker.set_device_id(self.conn_id, primary_id);
                }

                self.send_response(xid, None, 0).await?;
                info!("<< _systemInfo: replied and refreshed power state (session_id={session_id}, renewed={is_renewed})");
                self.send_power_state(None).await?;

                if !self.is_established() {
                    let timeout = sessionless_timeout(xid, model);
                    *self.timeout_deadline.lock().await =
                        Some(tokio::time::Instant::now() + timeout);
                }
            }
            _ => {
                if let Some(id) = &identifier {
                    debug!("<< unhandled control message: {id} content={content}");
                }
                if xid.is_some() {
                    self.send_response(xid, None, 0).await?;
                }
            }
        }
        Ok(())
    }

    async fn handle_hid_command(&mut self, content: &Value, xid: Option<u64>) -> Result<()> {
        let command = content.get("_hidC").and_then(Value::as_int).unwrap_or(0);
        let state = content.get("_hBtS").and_then(Value::as_int).unwrap_or(0);
        let command_name = hid_command_name(command);
        self.send_response(xid, None, 0).await?;

        if hid_fires(command, state, &mut self.hid_held) {
            match command_name.as_str() {
                "volume_up" | "volume_down" => {
                    self.delegate.on_button(&command_name);
                    if let Some((vol, muted)) = self.delegate.get_audio_state() {
                        self.volume = vol;
                        self.muted = muted;
                    } else {
                        let step = 1.0 / 16.0;
                        if command_name == "volume_up" {
                            self.volume = (self.volume + step).min(1.0);
                        } else {
                            self.volume = (self.volume - step).max(0.0);
                        }
                        self.muted = false;
                        self.delegate.on_audio(self.volume, self.muted);
                    }
                    self.inspector.emit(
                        "audio_state",
                        &format!("{{\"volume\":{:.3},\"muted\":{}}}", self.volume, self.muted),
                    );
                    self.push_media_state(xid).await?;
                }
                "mute" => {
                    self.delegate.on_button(&command_name);
                    if let Some((vol, muted)) = self.delegate.get_audio_state() {
                        self.volume = vol;
                        self.muted = muted;
                    } else {
                        self.muted = !self.muted;
                        self.delegate.on_audio(self.volume, self.muted);
                    }
                    self.inspector.emit(
                        "audio_state",
                        &format!("{{\"volume\":{:.3},\"muted\":{}}}", self.volume, self.muted),
                    );
                    self.send_event(
                        "MediaControlStatus",
                        xid,
                        Some(Value::dict(vec![
                            Value::kv("MediaControlFlags", Value::Int(tv_state::media_flags())),
                            Value::kv("Muted", Value::Bool(self.muted)),
                        ])),
                    )
                    .await?;
                    self.send_event(
                        "_iMC",
                        xid,
                        Some(Value::dict(vec![Value::kv(
                            "_mcF",
                            Value::Int(tv_state::media_flags()),
                        )])),
                    )
                    .await?;
                }
                "power" => {
                    self.display_power_on = !self.display_power_on;
                    self.delegate.on_event(
                        EventKind::PowerState,
                        if self.display_power_on { "on" } else { "off" },
                    );
                    self.inspector.emit(
                        "power_state",
                        &format!("{{\"display_on\":{}}}", self.display_power_on),
                    );
                    self.delegate.on_button(&command_name);
                }
                _ => {
                    self.delegate.on_button(&command_name);
                }
            }
            self.inspector
                .emit("button", &format!("{{\"name\":\"{command_name}\"}}"));
        }
        Ok(())
    }

    async fn handle_media_control(&mut self, content: &Value, xid: Option<u64>) -> Result<()> {
        let command = content
            .get("MediaControlCommand")
            .or_else(|| content.get("_mcc"))
            .and_then(Value::as_int);
        let mut response = Value::dict(vec![]);
        match command {
            // GetVolume: report 0 while muted so the phone's volume HUD shows
            // an empty bar — the only visual mute feedback this protocol has.
            Some(5) => {
                if let Some((vol, muted)) = self.delegate.get_audio_state() {
                    self.volume = vol;
                    self.muted = muted;
                }
                response = Value::dict(vec![Value::kv(
                    "_vol",
                    Value::Double(if self.muted { 0.0 } else { self.volume }),
                )]);
            }
            // SetVolume
            Some(6) => {
                if let Some(requested) = content.get("_vol").and_then(Value::as_float) {
                    self.volume = requested.clamp(0.0, 1.0);
                    // Raising the level from the phone lifts the mute.
                    if self.volume > 0.0 {
                        self.muted = false;
                    }
                    self.delegate.on_audio(self.volume, self.muted);
                    self.inspector.emit(
                        "audio_state",
                        &format!("{{\"volume\":{:.3},\"muted\":{}}}", self.volume, self.muted),
                    );
                }
            }
            // SkipBy (MediaControlCommand 7), negative to go back (spec 008). The iOS 27 remote
            // sends `MessageKeySkipSeconds`, as the TV log of 2026-11-17 shows. pyatv sends `_skpS`.
            Some(7) => {
                let seconds = content
                    .get("MessageKeySkipSeconds")
                    .or_else(|| content.get("_skpS"))
                    .and_then(Value::as_float)
                    .unwrap_or(0.0);
                if seconds != 0.0 {
                    let name = format!("media_skip:{seconds}");
                    self.delegate.on_button(&name);
                }
            }
            // Play, pause, next, previous (spec 006 US2): to the media session of the TV.
            Some(c) if tv_state::command_button(c).is_some() => {
                let name = tv_state::command_button(c).unwrap_or_default();
                self.delegate.on_button(name);
                self.inspector.emit("button", &format!("{{\"name\":\"{name}\"}}"));
            }
            // GetCaptionSettings
            Some(12) => {
                response = Value::dict(vec![Value::kv("_cse", Value::Bool(false))]);
            }
            _ => {}
        }
        self.send_response(xid, Some(response), 0).await
    }

    /// Translate touchpad gestures into directional button presses (direction mode),
    /// pointer-style deltas (mouse mode), or trajectory preview only (idle mode).
    fn handle_touch(&mut self, content: &Value) {
        let phase = content.get("_tPh").and_then(Value::as_int).unwrap_or(0);
        let x = content.get("_cx").and_then(Value::as_float);
        let y = content.get("_cy").and_then(Value::as_float);

        let mode_u8 = self.trackpad_mode.load(Ordering::SeqCst);
        let mode = TrackpadMode::from_u8(mode_u8);

        if phase == 5 {
            self.touch_origin = None;
            self.touch_last = None;
            return;
        }

        if phase == 1 {
            // touch began
            if let (Some(x), Some(y)) = (x, y) {
                self.touch_origin = Some((x, y));
                self.touch_last = Some((x, y));
                self.touch_moved = false;
                if mode == TrackpadMode::Mouse {
                    self.delegate.on_touch(0.0, 0.0, TouchPhase::Began);
                }
                self.inspector
                    .emit("touch", "{\"phase\":1,\"dx\":0.0,\"dy\":0.0}");
            }
            return;
        }
        if phase != 2 && phase != 4 {
            return;
        }
        let (Some(origin), Some(x), Some(y)) = (self.touch_origin, x, y) else {
            return;
        };
        let position = (x, y);

        if phase != 4 {
            // intermediate move
            if let Some(last) = self.touch_last {
                let dx = position.0 - last.0;
                let dy = position.1 - last.1;
                if dx != 0.0 || dy != 0.0 {
                    if mode == TrackpadMode::Mouse {
                        self.touch_moved = true;
                        self.delegate.on_touch(dx, dy, TouchPhase::Moved);
                    }
                    self.inspector.emit(
                        "touch",
                        &format!("{{\"phase\":2,\"dx\":{:.1},\"dy\":{:.1}}}", dx, dy),
                    );
                }
            }
            self.touch_last = Some(position);
            if mode == TrackpadMode::Direction && !self.touch_moved {
                self.touch_moved = self.send_swipe(position.0 - origin.0, position.1 - origin.1);
            }
            return;
        }

        // phase == 4: finger lifted
        self.touch_origin = None;
        self.touch_last = None;
        let dx = position.0 - origin.0;
        let dy = position.1 - origin.1;
        let distance = dx.abs().max(dy.abs());

        if mode == TrackpadMode::Mouse {
            self.delegate.on_touch(dx, dy, TouchPhase::Ended);
        }
        self.inspector.emit(
            "touch",
            &format!("{{\"phase\":4,\"dx\":{:.1},\"dy\":{:.1}}}", dx, dy),
        );

        // In Idle mode: only emit touch trajectory for real-time preview, do not trigger any actions
        if mode == TrackpadMode::Idle {
            return;
        }

        if mode == TrackpadMode::Mouse {
            if distance < TAP_MAX_DISTANCE {
                self.delegate.on_event(EventKind::MouseClick, "");
                self.inspector.emit("button", "{\"name\":\"click\"}");
            }
            return;
        }

        // A swipe already fired while moving; lifting must not send it again or select.
        if self.touch_moved {
            return;
        }

        if distance < TAP_MAX_DISTANCE {
            self.delegate.on_button("select");
            self.inspector.emit("button", "{\"name\":\"select\"}");
            return;
        }

        self.send_swipe(dx, dy);
    }

    fn send_swipe(&self, dx: f64, dy: f64) -> bool {
        if !dx.is_finite() || !dy.is_finite() || dx.abs().max(dy.abs()) < SWIPE_MIN_DISTANCE {
            return false;
        }
        let direction = if dx.abs() > dy.abs() {
            if dx > 0.0 {
                "right"
            } else {
                "left"
            }
        } else if dy > 0.0 {
            "down"
        } else {
            "up"
        };
        self.delegate.on_button(direction);
        self.inspector
            .emit("button", &format!("{{\"name\":\"{direction}\"}}"));
        true
    }
}

impl Drop for CompanionSession {
    fn drop(&mut self) {
        if self.session_established.load(Ordering::SeqCst) {
            self.inspector.session_stopped();
        }
    }
}

/// Time to send `_sessionStart` after `_systemInfo`. Background probes (high bit in `xid`) close
/// fast, because the device opens its real connection only after the probe closes. The watch
/// sends probes too, but its real session can start up to 1.7 s late, so it gets 3 s.
pub(crate) fn sessionless_timeout(xid: Option<u64>, model: &str) -> std::time::Duration {
    let background = xid.is_some_and(|x| (x & 0x8000_0000) != 0);
    let millis = match (background, model.starts_with("Watch")) {
        (true, true) => 3_000,
        (true, false) => 1_000,
        (false, _) => 2_500,
    };
    std::time::Duration::from_millis(millis)
}

#[cfg(test)]
mod timeout_tests {
    use super::sessionless_timeout;
    use std::time::Duration;

    #[test]
    fn background_probe_of_a_phone_closes_fast() {
        assert_eq!(sessionless_timeout(Some(0x8000_0001), "iPhone17,1"), Duration::from_millis(1_000));
        assert_eq!(sessionless_timeout(Some(0x8000_0001), ""), Duration::from_millis(1_000));
    }

    #[test]
    fn watch_gets_time_to_start_its_session() {
        assert_eq!(sessionless_timeout(Some(0x8000_0001), "Watch7,5"), Duration::from_millis(3_000));
    }

    #[test]
    fn foreground_connection_keeps_the_default() {
        assert_eq!(sessionless_timeout(Some(1), "Watch7,5"), Duration::from_millis(2_500));
        assert_eq!(sessionless_timeout(None, "iPhone17,1"), Duration::from_millis(2_500));
    }
}

#[cfg(test)]
mod auth_tests {
    use super::*;
    use std::time::Duration;
    use tokio::net::{TcpListener, TcpStream};

    #[derive(Default)]
    struct Buttons(std::sync::Mutex<Vec<String>>);
    impl AtvDelegate for Buttons {
        fn on_button(&self, name: &str) {
            self.0.lock().unwrap().push(name.to_owned());
        }
    }

    async fn session() -> (CompanionSession, TcpStream, Arc<Buttons>) {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let client = TcpStream::connect(listener.local_addr().unwrap())
            .await
            .unwrap();
        let (server, _) = listener.accept().await.unwrap();
        let (_, writer) = server.into_split();
        let delegate = Arc::new(Buttons::default());
        let identity = DeviceIdentity {
            name: "Test".into(),
            device_id: "02:00:00:00:00:01".into(),
            mac_bytes: [2, 0, 0, 0, 0, 1],
            server_identifier: "test-server".into(),
            unique_id: "test-server".into(),
            private_key: [5; 32],
        };
        let session = CompanionSession::new(
            Arc::new(Mutex::new(writer)),
            delegate.clone(),
            &identity,
            1234,
            Arc::new(AtomicBool::new(false)),
            Arc::new(AtomicU8::new(0)),
            InspectorHub::new(),
            Arc::new(Mutex::new(DeviceRegistry::new(Duration::from_secs(3600)))),
            Arc::new(Mutex::new(ActiveConnectionTracker::new())),
            1,
            "127.0.0.1".into(),
            Arc::new(AtomicBool::new(false)),
            Arc::new(Mutex::new(
                crate::pairing::PairingStore::load(None).unwrap(),
            )),
        );
        (session, client, delegate)
    }

    #[tokio::test]
    async fn swipes_fire_before_lift_once_and_do_not_become_taps() {
        for (dx, dy, name) in [
            (200.0, 0.0, "right"),
            (-200.0, 0.0, "left"),
            (0.0, 200.0, "down"),
            (0.0, -200.0, "up"),
        ] {
            let (mut session, _client, buttons) = session().await;
            let touch = |phase, x, y| {
                Value::dict(vec![
                    Value::kv("_tPh", Value::Int(phase)),
                    Value::kv("_cx", Value::Double(x)),
                    Value::kv("_cy", Value::Double(y)),
                ])
            };
            session.handle_touch(&touch(1, 500.0, 500.0));
            session.handle_touch(&touch(2, 510.0, 510.0));
            assert!(buttons.0.lock().unwrap().is_empty());
            session.handle_touch(&touch(2, 500.0 + dx, 500.0 + dy));
            assert_eq!(*buttons.0.lock().unwrap(), vec![name]);
            session.handle_touch(&touch(2, 500.0 + dx * 2.0, 500.0 + dy * 2.0));
            session.handle_touch(&touch(4, 500.0, 500.0));
            assert_eq!(*buttons.0.lock().unwrap(), vec![name]);
            session.handle_touch(&touch(1, 500.0, 500.0));
            session.handle_touch(&touch(4, 501.0, 501.0));
            assert_eq!(*buttons.0.lock().unwrap(), vec![name, "select"]);
        }
    }

    #[tokio::test]
    async fn cancelled_touch_does_not_generate_a_spurious_direction_or_select() {
        let (mut session, _client, buttons) = session().await;
        for (phase, x, y) in [(1, 500.0, 500.0), (5, 0.0, 0.0), (4, 500.0, 500.0)] {
            session.handle_touch(&Value::dict(vec![
                Value::kv("_tPh", Value::Int(phase)),
                Value::kv("_cx", Value::Double(x)),
                Value::kv("_cy", Value::Double(y)),
            ]));
        }
        assert!(buttons.0.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn direction_buttons_fire_on_down_without_duplicate_on_up() {
        let (mut session, _client, buttons) = session().await;
        session.cipher = Some(CompanionCipher::new(&[0; 32], &[0; 32], 12).unwrap());
        for command in 1..=4 {
            for state in [1, 2] {
                let before = buttons.0.lock().unwrap().len();
                session
                    .handle_hid_command(
                        &Value::dict(vec![
                            Value::kv("_hidC", Value::Int(command)),
                            Value::kv("_hBtS", Value::Int(state)),
                        ]),
                        None,
                    )
                    .await
                    .unwrap();
                assert_eq!(
                    buttons.0.lock().unwrap().len(),
                    before + usize::from(state == 1)
                );
            }
        }
        assert_eq!(
            *buttons.0.lock().unwrap(),
            vec!["up", "down", "left", "right"]
        );
    }

    #[test]
    fn watch_buttons_act_once_and_the_crown_acts_on_each_step() {
        let mut held = None;
        // iPhone: 1 down, 2 up.
        assert!(!hid_fires(14, 1, &mut held));
        assert!(hid_fires(14, 2, &mut held));
        assert!(hid_fires(2, 1, &mut held));
        assert!(!hid_fires(2, 2, &mut held));
        // Apple Watch: 1 down, 0 up.
        assert!(!hid_fires(14, 1, &mut held));
        assert!(hid_fires(14, 0, &mut held));
        assert!(hid_fires(2, 1, &mut held));
        assert!(!hid_fires(2, 0, &mut held));
        // Digital Crown: a single 0 for each step.
        assert!(hid_fires(8, 0, &mut held));
        assert!(hid_fires(8, 0, &mut held));
        assert!(hid_fires(9, 0, &mut held));
    }

    #[tokio::test]
    async fn unauthenticated_control_and_verify_without_proof_are_rejected() {
        let (mut session, _client, buttons) = session().await;
        assert!(session
            .handle_frame(FrameType::EOpack, &[], &[8, 0, 0, 0])
            .await
            .is_err());
        assert!(session
            .pair_verify_m3(&std::collections::BTreeMap::new())
            .await
            .is_err());
        assert!(session
            .pair_setup_m5(&std::collections::BTreeMap::new())
            .await
            .is_err());
        assert!(!session.verified);
        assert!(buttons.0.lock().unwrap().is_empty());
    }

    #[tokio::test]
    async fn only_stored_controller_with_valid_signature_can_control() {
        for (known, valid) in [(false, true), (true, false), (true, true)] {
            let (mut session, _client, buttons) = session().await;
            let controller = SigningKey::from_bytes(&[7; 32]);
            if known {
                session
                    .pairings
                    .lock()
                    .await
                    .insert(b"phone", controller.verifying_key().to_bytes())
                    .unwrap();
            }
            let private = StaticSecret::from([9; 32]);
            let public = X25519PublicKey::from(&private);
            let mut m1 = std::collections::BTreeMap::new();
            m1.insert(tags::PUBLIC_KEY, public.as_bytes().to_vec());
            session.pair_verify_m1(&m1).await.unwrap();
            let shared = private.diffie_hellman(&session.verify_pub);
            let encrypt_key = hkdf_expand(
                "Pair-Verify-Encrypt-Salt",
                "Pair-Verify-Encrypt-Info",
                shared.as_bytes(),
            );
            let signed = [
                public.as_bytes().as_slice(),
                b"phone",
                session.verify_pub.as_bytes(),
            ]
            .concat();
            let signature = controller
                .sign(if valid { &signed } else { b"forged" })
                .to_bytes();
            let mut cipher = CompanionCipher::new(&encrypt_key, &encrypt_key, 8).unwrap();
            let encrypted = cipher
                .encrypt(
                    &tlv::write(&[(tags::IDENTIFIER, b"phone"), (tags::SIGNATURE, &signature)]),
                    None,
                    Some(b"PV-Msg03"),
                )
                .unwrap();
            let mut m3 = std::collections::BTreeMap::new();
            m3.insert(tags::ENCRYPTED_DATA, encrypted);
            assert_eq!(session.pair_verify_m3(&m3).await.is_ok(), known && valid);
            assert_eq!(session.verified, known && valid);
            if session.verified {
                let mut cipher = CompanionCipher::new(
                    &hkdf_expand("", "ClientEncrypt-main", shared.as_bytes()),
                    &hkdf_expand("", "ServerEncrypt-main", shared.as_bytes()),
                    12,
                )
                .unwrap();
                let data = Value::dict(vec![
                    Value::kv("_i", Value::str("_hidC")),
                    Value::kv(
                        "_c",
                        Value::dict(vec![
                            Value::kv("_hidC", Value::Int(4)),
                            Value::kv("_hBtS", Value::Int(1)),
                        ]),
                    ),
                ]);
                let plain = opack::pack(&data);
                let length = plain.len() + 16;
                let header = [8, (length >> 16) as u8, (length >> 8) as u8, length as u8];
                let payload = cipher.encrypt(&plain, Some(&header), None).unwrap();
                session
                    .handle_frame(FrameType::EOpack, &payload, &header)
                    .await
                    .unwrap();
                assert_eq!(*buttons.0.lock().unwrap(), vec!["right"]);
            } else {
                assert!(buttons.0.lock().unwrap().is_empty());
            }
        }
    }

    #[tokio::test]
    async fn a_repeated_verify_start_gets_a_new_key() {
        let (mut session, _client, _) = session().await;
        let public = X25519PublicKey::from(&StaticSecret::from([9; 32]));
        let m1 = std::collections::BTreeMap::from([(tags::PUBLIC_KEY, public.as_bytes().to_vec())]);
        session.pair_verify_m1(&m1).await.unwrap();
        let first = session.verify_pub.to_bytes();
        session.pair_verify_m1(&m1).await.unwrap();
        assert_ne!(first, session.verify_pub.to_bytes());
    }

    #[tokio::test]
    async fn a_silent_client_has_a_deadline_and_an_established_session_has_none() {
        let (mut session, _client, _) = session().await;
        assert!(session.timeout_deadline.lock().await.is_some());

        *session.timeout_deadline.lock().await = None;
        session.session_established.store(true, Ordering::SeqCst);
        session.cipher = Some(CompanionCipher::new(&[1; 32], &[2; 32], 12).unwrap());
        let info = Value::dict(vec![
            Value::kv("_i", Value::str("_systemInfo")),
            Value::kv("_x", Value::Int(1)),
            Value::kv("_c", Value::dict(vec![Value::kv("_pubID", Value::str("phone"))])),
        ]);
        session.handle_control(&info).await.unwrap();
        assert!(session.timeout_deadline.lock().await.is_none());
    }

    #[tokio::test]
    async fn a_wrong_pin_counts_and_does_not_prove_the_setup() {
        let (mut session, _client, _) = session().await;
        for _ in 0..5 {
            session.setup_proven = false;
            session.srp = SrpServer::new(1234, &[3; 32]);
            let m3 = std::collections::BTreeMap::from([
                (tags::PUBLIC_KEY, vec![5u8; 384]),
                (tags::PROOF, vec![0u8; 64]),
            ]);
            assert!(session.pair_setup_m3(&m3).await.is_err());
            assert!(!session.setup_proven);
        }
        assert!(session.pair_setup_m1().await.is_err(), "the pairing is locked");
    }
}
