package ua.kinoteka.app.util

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAKeyGenParameterSpec
import java.security.spec.X509EncodedKeySpec

enum class LocalAdbTestStatus {
    DISABLED,
    REACHABLE,
    AUTH_AUTHENTICATED,
    AUTH_KEY_SENT,
    AUTH_REQUIRED,
    CONNECTION_REFUSED,
    ERROR
}

data class LocalAdbTestResult(
    val status: LocalAdbTestStatus,
    val diagnosticCode: String,
    val messageUk: String,
    val isOk: Boolean
)

/**
 * Lightweight Android ADB protocol client for opt-in loopback (`127.0.0.1:<port>`) automation.
 * Generates and persists a 2048-bit RSA keypair inside app-private `filesDir/adb` and implements
 * the AOSP `CNXN` + `AUTH` (`0x48545541`) challenge-response handshake (`ADB_AUTH_TOKEN`,
 * `ADB_AUTH_SIGNATURE`, and `ADB_AUTH_RSAPUBLICKEY`).
 */
object LocalAdbClient {

    private const val A_CNXN = 0x4E584E43 // "CNXN"
    private const val A_AUTH = 0x48545541 // "AUTH"
    private const val A_OPEN = 0x4E45504F // "OPEN"

    private const val ADB_VERSION = 0x01000000
    private const val ADB_MAXDATA = 4096

    private const val ADB_AUTH_TOKEN = 1
    private const val ADB_AUTH_SIGNATURE = 2
    private const val ADB_AUTH_RSAPUBLICKEY = 3

    private const val RSA_KEY_BITS = 2048
    private const val RSA_NUM_WORDS = RSA_KEY_BITS / 32 // 64

    // DER-encoded DigestInfo prefix for SHA-1 (RFC 3447) expected by adbd's RSA_verify(NID_sha1, ...)
    private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(
        0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2B, 0x0E,
        0x03, 0x02, 0x1A, 0x05, 0x00, 0x04, 0x14
    )

    private val keyLock = Any()
    @Volatile
    private var cachedKeyPair: KeyPair? = null

    private data class AdbPacket(
        val cmd: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray
    )

    private data class HandshakeOutcome(
        val status: LocalAdbTestStatus,
        val diagnosticCode: String,
        val messageUk: String,
        val isOk: Boolean
    )

    /**
     * Loads the persisted 2048-bit RSA keypair from app-private storage (`filesDir/adb`) or
     * generates and saves a new keypair on first use.
     */
    fun getOrCreateKeyPair(context: Context): KeyPair {
        cachedKeyPair?.let { return it }
        synchronized(keyLock) {
            cachedKeyPair?.let { return it }
            val adbDir = File(context.applicationContext.filesDir, "adb").apply { mkdirs() }
            val privFile = File(adbDir, "adbkey.pkcs8")
            val pubFile = File(adbDir, "adbkey.x509")

            if (privFile.exists() && pubFile.exists()) {
                val loaded = runCatching {
                    val kf = KeyFactory.getInstance("RSA")
                    val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes())) as RSAPrivateKey
                    val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes())) as RSAPublicKey
                    KeyPair(pub, priv)
                }.getOrNull()
                if (loaded != null) {
                    cachedKeyPair = loaded
                    return loaded
                }
                AppLogger.warn(LogSource.APP, "Local ADB RSA keypair corrupted; regenerating in filesDir/adb")
            }

            val gen = KeyPairGenerator.getInstance("RSA")
            gen.initialize(RSAKeyGenParameterSpec(RSA_KEY_BITS, RSAKeyGenParameterSpec.F4))
            val pair = gen.generateKeyPair()
            runCatching {
                privFile.writeBytes(pair.private.encoded)
                pubFile.writeBytes(pair.public.encoded)
                privFile.setReadable(false, false)
                privFile.setReadable(true, true)
                privFile.setWritable(false, false)
                privFile.setWritable(true, true)
            }.onFailure { err ->
                AppLogger.warn(LogSource.APP, "Failed to persist ADB RSA keypair: ${err.message}")
            }
            AppLogger.info(LogSource.APP, "Generated and persisted 2048-bit ADB RSA keypair in filesDir/adb")
            cachedKeyPair = pair
            return pair
        }
    }

    /**
     * Encodes an [RSAPublicKey] into Android `adbd`'s 524-byte `AndroidPubkey` little-endian
     * binary struct, Base64-encoded with a `" kinoteka@android\u0000"` suffix.
     */
    private fun encodeAndroidAdbPublicKey(publicKey: RSAPublicKey): ByteArray {
        val n = publicKey.modulus
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n0Inv = r32.subtract(n.mod(r32).modInverse(r32)).toInt()

        val r = BigInteger.ONE.shiftLeft(RSA_KEY_BITS)
        val rr = r.multiply(r).mod(n)

        val buf = ByteBuffer.allocate(4 + 4 + RSA_NUM_WORDS * 4 + RSA_NUM_WORDS * 4 + 4)
            .order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(RSA_NUM_WORDS)
        buf.putInt(n0Inv)

        val nWords = toLittleEndianWords(n, RSA_NUM_WORDS)
        for (w in nWords) buf.putInt(w)

        val rrWords = toLittleEndianWords(rr, RSA_NUM_WORDS)
        for (w in rrWords) buf.putInt(w)

        buf.putInt(publicKey.publicExponent.toInt())

        val b64 = Base64.encodeToString(buf.array(), Base64.NO_WRAP)
        return "$b64 kinoteka@android\u0000".toByteArray(Charsets.UTF_8)
    }

    private fun toLittleEndianWords(value: BigInteger, wordCount: Int): IntArray {
        val out = IntArray(wordCount)
        var rem = value
        val mask = BigInteger.valueOf(0xFFFFFFFFL)
        for (i in 0 until wordCount) {
            out[i] = rem.and(mask).toInt()
            rem = rem.shiftRight(32)
        }
        return out
    }

    private fun signAdbToken(privateKey: RSAPrivateKey, token: ByteArray): ByteArray {
        val digestInfo = ByteArray(SHA1_DIGEST_INFO_PREFIX.size + token.size)
        System.arraycopy(SHA1_DIGEST_INFO_PREFIX, 0, digestInfo, 0, SHA1_DIGEST_INFO_PREFIX.size)
        System.arraycopy(token, 0, digestInfo, SHA1_DIGEST_INFO_PREFIX.size, token.size)
        val sig = Signature.getInstance("NONEwithRSA")
        sig.initSign(privateKey)
        sig.update(digestInfo)
        return sig.sign()
    }

    /**
     * Tests connectivity and full ADB RSA `AUTH` (`0x48545541`) handshake against `127.0.0.1:<port>`
     * for the Engineering Menu **"Тест ADB"** button.
     */
    suspend fun testConnection(
        context: Context,
        enabled: Boolean,
        port: Int
    ): LocalAdbTestResult = withContext(Dispatchers.IO) {
        if (!enabled) {
            AppLogger.info(LogSource.APP, "Local ADB test: disabled (configured target 127.0.0.1:$port)")
            return@withContext LocalAdbTestResult(
                status = LocalAdbTestStatus.DISABLED,
                diagnosticCode = "disabled",
                messageUk = "Локальний ADB вимкнено в Налаштуваннях (127.0.0.1:$port)",
                isOk = false
            )
        }
        if (port !in 1..65535) {
            AppLogger.warn(LogSource.APP, "Local ADB test: invalid_port (port=$port)")
            return@withContext LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = "invalid_port",
                messageUk = "Некоректний порт ADB: $port",
                isOk = false
            )
        }

        val startMs = SystemClock.elapsedRealtime()
        try {
            val keyPair = getOrCreateKeyPair(context)
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), 1000)
                socket.soTimeout = 2500
                val outcome = performHandshake(
                    out = socket.getOutputStream(),
                    inp = socket.getInputStream(),
                    keyPair = keyPair,
                    port = port,
                    startMs = startMs,
                    allowPublicKeyPromptWait = true
                )
                LocalAdbTestResult(
                    status = outcome.status,
                    diagnosticCode = outcome.diagnosticCode,
                    messageUk = outcome.messageUk,
                    isOk = outcome.isOk
                )
            }
        } catch (e: ConnectException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.warn(
                LogSource.APP,
                "Local ADB test: connection_refused on 127.0.0.1:$port (${elapsedMs}ms, ${e.message})"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.CONNECTION_REFUSED,
                diagnosticCode = "connection_refused",
                messageUk = "З'єднання відхилено на 127.0.0.1:$port (перевірте порт або локальний ADB)",
                isOk = false
            )
        } catch (e: SocketTimeoutException) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.warn(
                LogSource.APP,
                "Local ADB test: timeout on 127.0.0.1:$port (${elapsedMs}ms)"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = "timeout",
                messageUk = "Час очікування відповіді на 127.0.0.1:$port вичерпано ($elapsedMs мс)",
                isOk = false
            )
        } catch (e: Throwable) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            AppLogger.error(
                LogSource.APP,
                "Local ADB test: error on 127.0.0.1:$port (${elapsedMs}ms, ${e::class.java.simpleName}: ${e.message})"
            )
            LocalAdbTestResult(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = e::class.java.simpleName,
                messageUk = "Помилка підключення до 127.0.0.1:$port: ${e.message ?: e::class.java.simpleName}",
                isOk = false
            )
        }
    }

    /**
     * Connects to `127.0.0.1:<port>`, completes RSA `AUTH` handshake if challenged, and dispatches
     * the CloudStream search keyevent + `input text` shell command. Never throws to callers;
     * falls back cleanly to MainActivity + clipboard when unauthorized or unreachable.
     */
    fun dispatchSearchInjection(
        context: Context,
        port: Int,
        query: String
    ) {
        val startMs = SystemClock.elapsedRealtime()
        runCatching {
            val keyPair = getOrCreateKeyPair(context)
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), 700)
                socket.soTimeout = 1500
                val out = socket.getOutputStream()
                val inp = socket.getInputStream()

                val outcome = performHandshake(
                    out = out,
                    inp = inp,
                    keyPair = keyPair,
                    port = port,
                    startMs = startMs,
                    allowPublicKeyPromptWait = false
                )
                if (!outcome.isOk) {
                    AppLogger.info(
                        LogSource.APP,
                        "Local ADB search skipped (${outcome.diagnosticCode}); MainActivity + clipboard active"
                    )
                    return@runCatching
                }

                val escaped = query.replace("'", "'\\''").replace(" ", "%s")
                val shellCmd = "shell:input keyevent KEYCODE_SEARCH && sleep 0.5 && input text '$escaped' && input keyevent KEYCODE_ENTER\u0000"
                sendPacket(out, cmd = A_OPEN, arg0 = 1, arg1 = 0, payload = shellCmd.toByteArray(Charsets.UTF_8))
                AppLogger.info(
                    LogSource.APP,
                    "Local ADB 127.0.0.1:$port search injection dispatched (${outcome.diagnosticCode}, queryLen=${query.length})"
                )
            }
        }.onFailure { err ->
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            val code = when (err) {
                is ConnectException -> "connection_refused"
                is SocketTimeoutException -> "timeout"
                else -> err::class.java.simpleName
            }
            AppLogger.info(
                LogSource.APP,
                "Local ADB 127.0.0.1:$port search fallback ($code, ${elapsedMs}ms): ${err.message}; MainActivity + clipboard active"
            )
        }
    }

    private fun performHandshake(
        out: OutputStream,
        inp: InputStream,
        keyPair: KeyPair,
        port: Int,
        startMs: Long,
        allowPublicKeyPromptWait: Boolean
    ): HandshakeOutcome {
        sendPacket(
            out = out,
            cmd = A_CNXN,
            arg0 = ADB_VERSION,
            arg1 = ADB_MAXDATA,
            payload = "host::kinoteka\u0000".toByteArray(Charsets.UTF_8)
        )

        val first = readPacket(inp)
        val elapsed1 = SystemClock.elapsedRealtime() - startMs
        if (first.cmd == A_CNXN) {
            AppLogger.info(LogSource.APP, "Local ADB handshake: reachable on 127.0.0.1:$port (CNXN without AUTH, ${elapsed1}ms)")
            return HandshakeOutcome(
                status = LocalAdbTestStatus.REACHABLE,
                diagnosticCode = "reachable",
                messageUk = "Підключено до 127.0.0.1:$port ($elapsed1 мс)",
                isOk = true
            )
        }

        if (first.cmd != A_AUTH) {
            val hex = formatCmdHex(first.cmd)
            AppLogger.warn(LogSource.APP, "Local ADB handshake: unexpected_response on 127.0.0.1:$port (respCmd=$hex, ${elapsed1}ms)")
            return HandshakeOutcome(
                status = LocalAdbTestStatus.ERROR,
                diagnosticCode = "unexpected_response ($hex)",
                messageUk = "Неочікувана відповідь на 127.0.0.1:$port ($hex · $elapsed1 мс)",
                isOk = false
            )
        }

        // Step 1: Daemon sent AUTH(ADB_AUTH_TOKEN) -> sign token with RSA private key & send AUTH(ADB_AUTH_SIGNATURE)
        AppLogger.info(
            LogSource.APP,
            "Local ADB handshake: received AUTH (${formatCmdHex(first.cmd)}, arg0=${first.arg0}, tokenLen=${first.payload.size}); sending RSA signature"
        )
        val signature = signAdbToken(keyPair.private as RSAPrivateKey, first.payload)
        sendPacket(out, cmd = A_AUTH, arg0 = ADB_AUTH_SIGNATURE, arg1 = 0, payload = signature)

        val second = readPacket(inp)
        val elapsed2 = SystemClock.elapsedRealtime() - startMs
        if (second.cmd == A_CNXN) {
            AppLogger.info(
                LogSource.APP,
                "Local ADB handshake: auth_authenticated on 127.0.0.1:$port via RSA signature (${elapsed2}ms)"
            )
            return HandshakeOutcome(
                status = LocalAdbTestStatus.AUTH_AUTHENTICATED,
                diagnosticCode = "auth_authenticated",
                messageUk = "Авторизовано через RSA-ключ на 127.0.0.1:$port ($elapsed2 мс)",
                isOk = true
            )
        }

        if (second.cmd == A_AUTH) {
            // Step 2: Daemon did not recognize signature yet -> send Android-formatted RSA public key
            val adbPubKey = encodeAndroidAdbPublicKey(keyPair.public as RSAPublicKey)
            AppLogger.info(
                LogSource.APP,
                "Local ADB handshake: signature not yet trusted (${formatCmdHex(second.cmd)}); sending ADB RSA public key (${adbPubKey.size} bytes)"
            )
            sendPacket(out, cmd = A_AUTH, arg0 = ADB_AUTH_RSAPUBLICKEY, arg1 = 0, payload = adbPubKey)

            return try {
                val third = readPacket(inp)
                val elapsed3 = SystemClock.elapsedRealtime() - startMs
                if (third.cmd == A_CNXN) {
                    AppLogger.info(
                        LogSource.APP,
                        "Local ADB handshake: auth_authenticated on 127.0.0.1:$port after sending RSA public key (${elapsed3}ms)"
                    )
                    HandshakeOutcome(
                        status = LocalAdbTestStatus.AUTH_AUTHENTICATED,
                        diagnosticCode = "auth_authenticated",
                        messageUk = "Авторизовано через RSA-ключ на 127.0.0.1:$port ($elapsed3 мс)",
                        isOk = true
                    )
                } else {
                    val hex = formatCmdHex(third.cmd)
                    AppLogger.warn(
                        LogSource.APP,
                        "Local ADB handshake: auth_required on 127.0.0.1:$port after public key (respCmd=$hex, ${elapsed3}ms)"
                    )
                    HandshakeOutcome(
                        status = LocalAdbTestStatus.AUTH_REQUIRED,
                        diagnosticCode = "auth_required ($hex)",
                        messageUk = "Потрібне підтвердження ADB-ключа на пристрої ($hex)",
                        isOk = false
                    )
                }
            } catch (_: SocketTimeoutException) {
                val elapsed3 = SystemClock.elapsedRealtime() - startMs
                AppLogger.info(
                    LogSource.APP,
                    "Local ADB handshake: auth_key_sent to 127.0.0.1:$port (awaiting user approval on device, ${elapsed3}ms, promptWait=$allowPublicKeyPromptWait)"
                )
                HandshakeOutcome(
                    status = LocalAdbTestStatus.AUTH_KEY_SENT,
                    diagnosticCode = "auth_key_sent",
                    messageUk = "RSA-ключ надіслано на 127.0.0.1:$port — підтвердіть дозвіл налагодження на екрані та повторіть тест",
                    isOk = false
                )
            }
        }

        val hex = formatCmdHex(second.cmd)
        AppLogger.warn(
            LogSource.APP,
            "Local ADB handshake: auth_required on 127.0.0.1:$port (respCmd=$hex, ${elapsed2}ms)"
        )
        return HandshakeOutcome(
            status = LocalAdbTestStatus.AUTH_REQUIRED,
            diagnosticCode = "auth_required ($hex)",
            messageUk = "Потрібна авторизація ADB на 127.0.0.1:$port ($hex)",
            isOk = false
        )
    }

    private fun sendPacket(out: OutputStream, cmd: Int, arg0: Int, arg1: Int, payload: ByteArray) {
        var checksum = 0
        for (b in payload) checksum += (b.toInt() and 0xFF)
        val buf = ByteBuffer.allocate(24 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(cmd)
        buf.putInt(arg0)
        buf.putInt(arg1)
        buf.putInt(payload.size)
        buf.putInt(checksum)
        buf.putInt(cmd xor -1)
        buf.put(payload)
        out.write(buf.array())
        out.flush()
    }

    private fun readPacket(inp: InputStream): AdbPacket {
        val header = readExact(inp, 24)
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.int
        val arg0 = bb.int
        val arg1 = bb.int
        val dataLen = bb.int
        bb.int // checksum
        bb.int // magic
        val safeLen = dataLen.coerceIn(0, 65536)
        val payload = if (safeLen > 0) readExact(inp, safeLen) else ByteArray(0)
        return AdbPacket(cmd = cmd, arg0 = arg0, arg1 = arg1, payload = payload)
    }

    private fun readExact(inp: InputStream, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val n = inp.read(out, offset, length - offset)
            if (n < 0) throw EOFException("ADB stream closed after $offset/$length bytes")
            offset += n
        }
        return out
    }

    private fun formatCmdHex(cmd: Int): String =
        "0x${cmd.toUInt().toString(16).uppercase().padStart(8, '0')}"
}
