package `in`.nsaog.minepro

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    companion object {
        init {
            System.loadLibrary("minepro_mobile")
        }
    }

    private external fun detectHardwareJson(): String

    private val bgDark = Color.parseColor("#0B1324")
    private val surfaceDark = Color.parseColor("#111C33")
    private val borderBlue = Color.parseColor("#1E3A5F")
    private val accentBlue = Color.parseColor("#3B82F6")
    private val textPrimary = Color.WHITE
    private val textMuted = Color.parseColor("#94A3B8")

    private var activeTab = "Home"
    private var officialMode = false
    private lateinit var contentContainer: FrameLayout
    private val logs = mutableListOf("[MinePro Mobile] Initialized")

    private fun prefs() = getSharedPreferences("minepro_mobile", Context.MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgDark)
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(surfaceDark)
            setPadding(32, 28, 32, 24)
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "MinePro v1.2"
            textSize = 18f
            setTextColor(textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = activeAccountName()
            textSize = 13f
            setTextColor(Color.parseColor("#93C5FD"))
        })
        root.addView(topBar)

        // Main Content
        contentContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(contentContainer)

        // Bottom Navigation Bar (6 tabs)
        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(surfaceDark)
            setPadding(8, 12, 8, 16)
        }
        val tabs = listOf("Home", "Manage", "Discover", "Accounts", "Console", "Settings")
        for (tab in tabs) {
            val btn = Button(this).apply {
                text = tab
                textSize = 11f
                isAllCaps = false
                setTextColor(textPrimary)
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    activeTab = tab
                    renderTab()
                }
            }
            navBar.addView(btn)
        }
        root.addView(navBar)

        setContentView(root)
        renderTab()
    }

    private fun cardBg(): GradientDrawable = GradientDrawable().apply {
        setColor(surfaceDark)
        cornerRadius = 24f
        setStroke(2, borderBlue)
    }

    private fun primaryBtn(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(accentBlue)
            cornerRadius = 20f
        }
        setPadding(36, 20, 36, 20)
        setOnClickListener { onClick() }
    }

    private fun activeAccountName(): String {
        val arr = JSONArray(prefs().getString("accounts", "[]"))
        return if (arr.length() > 0) arr.getJSONObject(0).getString("name") else "Offline"
    }

    private fun getInstances(): JSONArray {
        return JSONArray(prefs().getString("instances", """[{"name":"smp","mc":"26.2","loader":"Fabric 0.20.1"}]"""))
    }

    private fun saveInstances(arr: JSONArray) {
        prefs().edit().putString("instances", arr.toString()).apply()
    }

    private fun renderTab() {
        contentContainer.removeAllViews()
        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
        }
        scroll.addView(box)
        contentContainer.addView(scroll)

        when (activeTab) {
            "Home" -> renderHome(box)
            "Manage" -> renderManage(box)
            "Discover" -> renderDiscover(box)
            "Accounts" -> renderAccounts(box)
            "Console" -> renderConsole(box)
            "Settings" -> renderSettings(box)
        }
    }

    private fun renderHome(box: LinearLayout) {
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(TextView(this).apply {
            text = if (officialMode) "Official" else "Custom"
            textSize = 14f
            setTextColor(textMuted)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row1.addView(primaryBtn(if (officialMode) "O" else "I") {
            officialMode = !officialMode
            renderTab()
        })
        box.addView(row1)

        val instances = getInstances()
        val currentName = if (officialMode) "1.1 (MC 26.3)" else if (instances.length() > 0) instances.getJSONObject(0).getString("name") else "No Instance"
        val currentSub = if (officialMode) "MinePro Official" else if (instances.length() > 0) "${instances.getJSONObject(0).getString("mc")} • ${instances.getJSONObject(0).getString("loader")}" else "Create an instance in Manage"

        box.addView(TextView(this).apply {
            text = currentName
            textSize = 30f
            setTextColor(textPrimary)
            setPadding(0, 24, 0, 6)
        })
        box.addView(TextView(this).apply {
            text = currentSub
            textSize = 14f
            setTextColor(textMuted)
            setPadding(0, 0, 0, 28)
        })

        box.addView(primaryBtn(if (officialMode) "Install Pack / Play" else "▶  Play") {
            logs.add("[Launch] Preparing $currentName...")
            Toast.makeText(this, "Preparing $currentName...", Toast.LENGTH_SHORT).show()
        })
    }

    private fun renderManage(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Manage Instances"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 20)
        })
        box.addView(primaryBtn("+ New Instance") {
            val input = EditText(this).apply { hint = "Instance name (e.g. Survival)" }
            AlertDialog.Builder(this)
                .setTitle("Create New Instance")
                .setView(input)
                .setPositiveButton("Create") { _, _ ->
                    val arr = getInstances()
                    arr.put(JSONObject().apply {
                        put("name", input.text.toString().ifBlank { "26.3" })
                        put("mc", "26.3")
                        put("loader", "Fabric")
                    })
                    saveInstances(arr)
                    renderTab()
                }
                .setNegativeButton("Cancel", null)
                .show()
        })

        val arr = getInstances()
        for (i in 0 until arr.length()) {
            val inst = arr.getJSONObject(i)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg()
                setPadding(28, 24, 28, 24)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 20
                }
            }
            card.addView(TextView(this).apply {
                text = inst.getString("name")
                textSize = 18f
                setTextColor(textPrimary)
            })
            card.addView(TextView(this).apply {
                text = "MC ${inst.getString("mc")} • ${inst.getString("loader")}"
                textSize = 13f
                setTextColor(textMuted)
            })
            box.addView(card)
        }
    }

    private fun renderDiscover(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Discover (Modrinth)"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 16)
        })
        val searchInput = EditText(this).apply {
            hint = "Search mods, modpacks, shaders..."
            setTextColor(textPrimary)
            setHintTextColor(textMuted)
        }
        val resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(searchInput)
        box.addView(primaryBtn("Search") {
            val q = searchInput.text.toString().trim()
            resultsBox.removeAllViews()
            thread {
                try {
                    val url = URL("https://api.modrinth.com/v2/search?query=${java.net.URLEncoder.encode(q, "UTF-8")}&limit=10")
                    val conn = url.openConnection() as HttpURLConnection
                    val body = conn.inputStream.bufferedReader().readText()
                    val hits = JSONObject(body).getJSONArray("hits")
                    runOnUiThread {
                        for (i in 0 until hits.length()) {
                            val h = hits.getJSONObject(i)
                            val card = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                background = cardBg()
                                setPadding(24, 20, 24, 20)
                                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                    topMargin = 16
                                }
                            }
                            card.addView(TextView(this).apply {
                                text = h.getString("title")
                                textSize = 16f
                                setTextColor(textPrimary)
                            })
                            card.addView(TextView(this).apply {
                                text = "by ${h.optString("author", "")} • ${h.optString("description", "")}"
                                textSize = 12f
                                setTextColor(textMuted)
                            })
                            resultsBox.addView(card)
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        Toast.makeText(this, "Search error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
        box.addView(resultsBox)
    }

    private fun renderAccounts(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Accounts & Profiles"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 20)
        })
        val input = EditText(this).apply {
            hint = "Offline username (3-16 chars)"
            setTextColor(textPrimary)
            setHintTextColor(textMuted)
        }
        box.addView(input)
        box.addView(primaryBtn("+ Add Offline Account") {
            val name = input.text.toString().trim()
            if (name.length in 3..16) {
                val arr = JSONArray(prefs().getString("accounts", "[]"))
                arr.put(JSONObject().apply { put("name", name); put("type", "Offline") })
                prefs().edit().putString("accounts", arr.toString()).apply()
                renderTab()
            }
        })
    }

    private fun renderConsole(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Console Logs"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 16)
        })
        box.addView(TextView(this).apply {
            text = logs.joinToString("\n")
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
        })
    }

    private fun renderSettings(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Settings & Auto-Hardware"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 16)
        })
        val hwText = try {
            val obj = JSONObject(detectHardwareJson())
            "Total RAM: ${obj.getLong("total_ram_mb")} MB\n" +
                "Auto-Allocated MC RAM: ${obj.getInt("recommended_mc_ram_mb")} MB\n" +
                "Architecture: ${obj.getString("cpu_arch")}\n" +
                "GPU: ${obj.getString("gpu_vendor")}\n" +
                "Renderer: ${obj.getString("renderer_mode")}"
        } catch (e: Exception) {
            "Hardware profile unavailable: ${e.message}"
        }
        box.addView(TextView(this).apply {
            text = hwText
            textSize = 14f
            setTextColor(Color.parseColor("#93C5FD"))
            background = cardBg()
            setPadding(28, 24, 28, 24)
        })
    }
}
