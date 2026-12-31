package io.github.henry753951.airplayremote.platform

import android.util.Log
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * A TCP server for short requests, with limits (spec 033 US1). A client cannot stop the app or the server:
 * an error of one client ends only its connection, and a client above the queue limit is closed.
 */
class SocketServer(
    private val tag: String,
    private val workers: Int,
    private val handle: (Socket) -> Unit,
) {
    private var socket: ServerSocket? = null
    private var pool: ThreadPoolExecutor? = null

    /** The port of the running server, or null. */
    val port: Int? @Synchronized get() = socket?.localPort

    /** Gives false when the port is busy. A second call does nothing. */
    @Synchronized
    fun start(port: Int): Boolean {
        if (socket != null) return true
        val server = try {
            ServerSocket(port)
        } catch (e: IOException) {
            Log.w(tag, "port $port busy: ${e.javaClass.simpleName}")
            return false
        }
        val executor = ThreadPoolExecutor(
            workers, workers, IDLE_SECONDS, TimeUnit.SECONDS, ArrayBlockingQueue(MAX_WAITING),
        ) { Thread(it, "${tag}Worker") }
        executor.allowCoreThreadTimeOut(true)
        socket = server
        pool = executor
        Thread({ acceptLoop(server, executor) }, "${tag}Accept").start()
        return true
    }

    @Synchronized
    fun stop() {
        runCatching { socket?.close() }
        pool?.shutdown()
        socket = null
        pool = null
    }

    private fun acceptLoop(server: ServerSocket, executor: ThreadPoolExecutor) {
        while (!server.isClosed) {
            val client = try {
                server.accept()
            } catch (e: IOException) {
                if (server.isClosed) return
                Log.w(tag, "accept failed: ${e.javaClass.simpleName}")
                Thread.sleep(ACCEPT_RETRY_MS)
                continue
            }
            try {
                executor.execute { serve(client) }
            } catch (_: RejectedExecutionException) {
                runCatching { client.close() }
            }
        }
    }

    private fun serve(client: Socket) {
        try {
            client.use(handle)
        } catch (_: IOException) {
            // The client closed the connection or sent nothing in time.
        } catch (e: RuntimeException) {
            // The class name only: a message can have data of the user.
            Log.e(tag, "request failed: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val MAX_WAITING = 32
        const val IDLE_SECONDS = 30L
        const val ACCEPT_RETRY_MS = 100L
    }
}

/**
 * The input of a socket with one deadline for the whole request. A socket timeout alone starts again with each
 * byte, so a client that sends one byte each few seconds keeps its worker.
 */
class DeadlineInput(
    private val socket: Socket,
    totalMs: Long,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
) : FilterInputStream(socket.getInputStream()) {
    private val end = now() + totalMs

    override fun read(): Int {
        arm()
        return super.read()
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        arm()
        return super.read(b, off, len)
    }

    private fun arm() {
        val left = end - now()
        if (left <= 0) throw SocketTimeoutException("request deadline")
        socket.soTimeout = left.toInt()
    }

    companion object {
        fun buffered(socket: Socket, totalMs: Long): InputStream = DeadlineInput(socket, totalMs).buffered()
    }
}
