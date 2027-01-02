package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import io.github.henry753951.airplayremote.launcher.ArtKey
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.ui.TvHomeEntry

/** Safe area: 80 pt at the sides, 60 pt at the top and bottom. */
internal val SafeH = 40.dp

internal val SafeV = 30.dp

/** Five-column grid: 320 pt tiles with 40 pt gaps. Tiles are 16:9, as Android TV banners. */
internal const val Columns = 5

internal val TileW = 160.dp
internal val TileH = 90.dp
internal val Gap = 20.dp

/** A focused tile grows into the gap and no further: 160 dp * 1.12 leaves 0.4 dp of each 10 dp. */
internal const val FocusGrow = 1.12f

internal val ShelfHeight = 124.dp

/** Where a focused lower row stops: its title stays just under the safe area. */
internal val RowPivot = 40.dp

internal val TileShape = RoundedCornerShape(10.dp)
internal val ActiveDot = Color(0xFF34C759)
internal val BadgeBlue = Color(0xFF0A84FF)

/** tvOS text styles (Medium weight) at 0.5 dp per pt. */
internal object TvType {
    val Clock = 76.sp
    val Title1 = 38.sp
    val Title3 = 24.sp
    val Headline = 19.sp
    val Body = 15.sp
    val Caption = 13.sp
}

/** What the item in focus shows in the title area and the backdrop. */
internal data class FocusInfo(
    val title: String,
    val subtitle: String,
    val pkg: String? = null,
    val artKey: ArtKey? = null,
    val entry: TvHomeEntry? = null,
    /** Art of a focused program (US5): the Top Shelf shows it large. */
    val art: android.graphics.Bitmap? = null,
    val artColor: Int? = null,
    /** Link of the art, for the large version in the Top Shelf. */
    val artUri: String? = null,
    /** 006 T059: the weather next to the clock has the focus; the title area shows the forecast. */
    val forecast: Boolean = false,
    /** Spec 034: the widget in focus. The title area shows its details also over a card. */
    val widget: Widget? = null,
    /** Spec 034 US8: the weather behind the forecast, and the tile that the rain falls on. */
    val scene: WeatherScene? = null,
    val spot: WeatherSpot? = null,
)

@OptIn(ExperimentalFoundationApi::class)
internal val NoVerticalBringIntoView = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/** The frame of the tile in move mode. */
internal val SelectedFrame = Color(0xFF5AC8FA)
