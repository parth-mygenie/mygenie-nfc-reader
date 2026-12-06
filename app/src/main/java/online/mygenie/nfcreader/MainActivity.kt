package online.mygenie.nfcreader

import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvLastUid: TextView
    private lateinit var etBridgeUrl: EditText
    private lateinit var btnSave: Button
    private lateinit var prefs: SharedPreferences
    private var nfcAdapter: NfcAdapter? = null
    private lateinit var pendingIntent: PendingIntent

    companion object {
        private const val PREF_FILE = "rfid_prefs"
        private const val PREF_URL  = "bridge_url"
        private const val DEFAULT_URL = "http://localhost:8765/api/rfid/scan"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus   = findViewById(R.id.tvStatus)
        tvLastUid  = findViewById(R.id.tvLastUid)
        etBridgeUrl = findViewById(R.id.etBridgeUrl)
        btnSave    = findViewById(R.id.btnSave)

        prefs = getSharedPreferences(PREF_FILE, MODE_PRIVATE)
        etBridgeUrl.setText(prefs.getString(PREF_URL, DEFAULT_URL))

        btnSave.setOnClickListener {
            prefs.edit().putString(PREF_URL, etBridgeUrl.text.toString().trim()).apply()
            tvStatus.text = "URL saved."
        }

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (nfcAdapter == null) {
            tvStatus.text = "NFC not available on this device."
            return
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags
        )

        // Handle intent if the app was cold-started via an NFC tap
        handleNfcIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (nfcAdapter == null) return
        if (nfcAdapter!!.isEnabled) {
            nfcAdapter!!.enableForegroundDispatch(this, pendingIntent, null, null)
            tvStatus.text = "Ready — tap an NFC / RFID card"
        } else {
            tvStatus.text = "NFC is disabled. Enable it in Settings → Connections → NFC."
        }
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    // Called when a card is tapped while the app is already in the foreground
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNfcIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent) {
        val action = intent.action ?: return
        if (action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED) return

        @Suppress("DEPRECATION")
        val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG) ?: return
        val uid = tag.id.joinToString("") { "%02X".format(it) }

        tvLastUid.text = "Last UID:  $uid"
        tvStatus.text  = "Sending…"

        val bridgeUrl = prefs.getString(PREF_URL, DEFAULT_URL)!!

        lifecycleScope.launch(Dispatchers.IO) {
            val message = try {
                val conn = URL(bridgeUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 3_000
                conn.readTimeout    = 3_000
                conn.requestMethod  = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { os ->
                    os.write("""{"uid":"$uid"}""".toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) "Sent ✓  (HTTP $code)" else "Server error: $code"
            } catch (e: Exception) {
                "Bridge offline — ${e.message}"
            }

            withContext(Dispatchers.Main) {
                tvStatus.text = message
            }
        }
    }
}
