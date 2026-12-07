package es.ebano.training

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest

/**
 * Pruebas de la descarga endurecida: reanudar con Range, comprobar la huella y no dejar basura.
 * Se sirve con un servidor mínimo sobre ServerSocket, que sí existe en la prueba de JVM.
 */
class DescargasTest {

    private lateinit var socket: ServerSocket
    private lateinit var hilo: Thread
    private lateinit var contenido: ByteArray
    private var peticionesRange = 0

    private val sha: String
        get() = MessageDigest.getInstance("SHA-256").digest(contenido)
            .joinToString("") { "%02x".format(it) }

    @Before
    fun arrancar() {
        // 1 MB de bytes que se repiten: así se detecta si se empalma mal al reanudar
        contenido = ByteArray(1024 * 1024) { (it % 251).toByte() }
        socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        hilo = Thread {
            while (!socket.isClosed) {
                try {
                    socket.accept().use { s ->
                        val lector = s.getInputStream().bufferedReader()
                        var rango = 0L
                        lector.readLine()                       // la línea de la petición
                        while (true) {
                            val linea = lector.readLine() ?: break
                            if (linea.isEmpty()) break
                            if (linea.startsWith("Range:", ignoreCase = true)) {
                                rango = linea.substringAfter("bytes=").substringBefore("-")
                                    .trim().toLongOrNull() ?: 0L
                            }
                        }
                        if (rango > 0) peticionesRange++
                        val cuerpo = contenido.copyOfRange(rango.toInt(), contenido.size)
                        val cabecera = buildString {
                            append(if (rango > 0) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                            append("Content-Length: ${cuerpo.size}\r\n")
                            if (rango > 0) {
                                append("Content-Range: bytes $rango-${contenido.size - 1}/${contenido.size}\r\n")
                            }
                            append("Connection: close\r\n\r\n")
                        }
                        s.getOutputStream().apply {
                            write(cabecera.toByteArray())
                            write(cuerpo)
                            flush()
                        }
                    }
                } catch (e: Exception) {
                    // socket cerrado al terminar la prueba
                }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    @After
    fun parar() {
        try { socket.close() } catch (e: Exception) { }
    }

    private fun url() = "http://127.0.0.1:${socket.localPort}/f"

    @Test
    fun `descarga entera y comprueba la huella`() {
        val destino = File.createTempFile("descarga", ".bin").also { it.delete() }
        destino.deleteOnExit()
        val f = Descargas.descargar(
            url(), destino, contenido.size.toLong(), sha256Esperado = sha
        )
        assertNotNull(f)
        assertEquals(contenido.size.toLong(), f!!.length())
        assertTrue(f.readBytes().contentEquals(contenido))
    }

    @Test
    fun `reanuda desde el trozo que ya habia`() {
        val carpeta = createTempDir()
        val destino = File(carpeta, "modelo.onnx")
        val parte = File(carpeta, "modelo.onnx.part")
        parte.writeBytes(contenido.copyOfRange(0, contenido.size / 2))
        val f = Descargas.descargar(
            url(), destino, contenido.size.toLong(), sha256Esperado = sha
        )
        assertNotNull(f)
        assertTrue("debería haber pedido el resto con Range", peticionesRange >= 1)
        assertTrue(f!!.readBytes().contentEquals(contenido))
    }

    @Test
    fun `si la huella no cuadra no queda archivo`() {
        val carpeta = createTempDir()
        val destino = File(carpeta, "malo.onnx")
        val f = Descargas.descargar(
            url(), destino, contenido.size.toLong(), sha256Esperado = "0".repeat(64)
        )
        assertNull(f)
        assertTrue("no debe quedar el archivo bueno", !destino.exists())
    }
}
