package `in`.nsaog.minepro

import android.graphics.Color
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    companion object {
        init {
            System.loadLibrary("minepro_mobile")
        }
    }

    private external fun detectHardwareJson(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1324"))
            setPadding(48, 64, 48, 48)
        }

        val title = TextView(this).apply {
            text = "MinePro Mobile"
            textSize = 26f
            setTextColor(Color.WHITE)
        }
        root.addView(title)

        val hwText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(0, 24, 0, 0)
            text = try {
                val obj = JSONObject(detectHardwareJson())
                "RAM: ${obj.getLong("total_ram_mb")} MB (Allocated: ${obj.getInt("recommended_mc_ram_mb")} MB)\n" +
                    "Arch: ${obj.getString("cpu_arch")} | GPU: ${obj.getString("gpu_vendor")}\n" +
                    "Renderer: ${obj.getString("renderer_mode")}"
            } catch (e: Exception) {
                "Hardware detection ready (load native lib): ${e.message}"
            }
        }
        root.addView(hwText)

        setContentView(root)
    }
}
