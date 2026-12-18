package `in`.nsaog.minepro

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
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
        var nativeLoaded = false
        init {
            try {
                System.loadLibrary("minepro_mobile")
                nativeLoaded = true
            } catch (_: UnsatisfiedLinkError) {
                nativeLoaded = false
            }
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
    private lateinit var topAccountLabel: TextView
    private lateinit var progressBar: ProgressBar
    private val logs = mutableListOf("[MinePro Mobile] Ready")
    private val mcVersions = mutableListOf("26.4", "26.3", "26.2", "1.21.4", "1.21.1", "1.20.4", "1.20.1")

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
            setPadding(32, 24, 32, 20)
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "MinePro v1.2"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topAccountLabel = TextView(this).apply {
            text = "● ${activeAccountName()}"
            textSize = 13f
            setTextColor(Color.parseColor("#93C5FD"))
        }
        topBar.addView(topAccountLabel)
        root.addView(topBar)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            progress = 0
            visibility = View.GONE
        }
        root.addView(progressBar)

        contentContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(contentContainer)

        // Bottom Navigation Bar
        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(surfaceDark)
            setPadding(4, 10, 4, 14)
        }
        val tabs = listOf(
            "Home" to "🏠\nHome",
            "Manage" to "📦\nManage",
            "Discover" to "🔍\nDiscover",
            "Accounts" to "👤\nAccounts",
            "Console" to "💻\nConsole",
            "Settings" to "⚙\nSettings"
        )
        for ((key, label) in tabs) {
            val btn = Button(this).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                setTextColor(textPrimary)
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    activeTab = key
                    renderTab()
                }
            }
            navBar.addView(btn)
        }
        root.addView(navBar)

        setContentView(root)
        fetchMojangVersions()
        renderTab()
    }

    private fun fetchMojangVersions() {
        thread {
            try {
                val conn = URL("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").openConnection() as HttpURLConnection
                val body = conn.inputStream.bufferedReader().readText()
                val arr = JSONObject(body).getJSONArray("versions")
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val v = arr.getJSONObject(i)
                    if (v.getString("type") == "release") {
                        list.add(v.getString("id"))
                        if (list.size >= 25) break
                    }
                }
                if (list.isNotEmpty()) {
                    runOnUiThread {
                        mcVersions.clear()
                        mcVersions.addAll(list)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    private fun safeHardwareJson(): String {
        if (nativeLoaded) {
            return try { detectHardwareJson() } catch (_: Throwable) { fallbackHardwareJson() }
        }
        return fallbackHardwareJson()
    }

    private fun fallbackHardwareJson(): String {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalMb = mi.totalMem / (1024 * 1024)
        val recMb = when {
            totalMb <= 2200 -> 800
            totalMb <= 3500 -> 1200
            totalMb <= 4500 -> 1800
            totalMb <= 6500 -> 2600
            else -> 3500
        }
        val arch = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        return JSONObject().apply {
            put("total_ram_mb", totalMb)
            put("recommended_mc_ram_mb", recMb)
            put("cpu_arch", arch)
            put("gpu_vendor", android.os.Build.HARDWARE)
            put("renderer_mode", "gl4es_compat")
        }.toString()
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
        if (activeTab == "Home") {
            renderHome()
            return
        }
        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
        }
        scroll.addView(box)
        contentContainer.addView(scroll)

        when (activeTab) {
            "Manage" -> renderManage(box)
            "Discover" -> renderDiscover(box)
            "Accounts" -> renderAccounts(box)
            "Console" -> renderConsole(box)
            "Settings" -> renderSettings(box)
        }
    }

    private fun renderHome() {
        val frame = FrameLayout(this)

        // Full-bleed PC wallpaper
        val bgImg = ImageView(this).apply {
            setImageResource(R.drawable.home_bg)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        frame.addView(bgImg)

        // Subtle dark overlay
        frame.addView(View(this).apply {
            setBackgroundColor(Color.argb(110, 8, 14, 28))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })

        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        // Logo in upper-middle
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.home_title)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = 40
                bottomMargin = 40
            }
        }
        overlay.addView(logo)

        // Bottom-anchored launch controls
        val bottomBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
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
        bottomBox.addView(row1)

        val instances = getInstances()
        val currentName = if (officialMode) "1.1 (MC 26.3)" else if (instances.length() > 0) instances.getJSONObject(0).getString("name") else "No Instance"
        val currentSub = if (officialMode) "MinePro Official" else if (instances.length() > 0) "${instances.getJSONObject(0).getString("mc")} • ${instances.getJSONObject(0).getString("loader")}" else "Create an instance in Manage"

        bottomBox.addView(TextView(this).apply {
            text = currentName
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textPrimary)
            setPadding(0, 12, 0, 4)
        })
        bottomBox.addView(TextView(this).apply {
            text = currentSub
            textSize = 13f
            setTextColor(textMuted)
            setPadding(0, 0, 0, 20)
        })
        bottomBox.addView(primaryBtn(if (officialMode) "Install Pack / Play" else "▶  Play") {
            progressBar.visibility = View.VISIBLE
            progressBar.progress = 35
            logs.add("[Launch] Preparing $currentName...")
            Toast.makeText(this, "Preparing $currentName...", Toast.LENGTH_SHORT).show()
        })

        overlay.addView(bottomBox)
        frame.addView(overlay)
        contentContainer.addView(frame)
    }

    private fun renderManage(box: LinearLayout) {
        box.addView(TextView(this).apply {
            text = "Manage Instances"
            textSize = 22f
            setTextColor(textPrimary)
            setPadding(0, 0, 0, 20)
        })
        box.addView(primaryBtn("+ New Instance") {
            val dialogBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 32, 48, 16)
            }
            val nameInput = EditText(this).apply { hint = "Instance name (e.g. Survival)" }
            val verSpinner = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, mcVersions)
            }
            val loaderSpinner = Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Vanilla", "Fabric", "Quilt", "Forge"))
            }
            dialogBox.addView(nameInput)
            dialogBox.addView(TextView(this).apply { text = "Minecraft Version"; setPadding(0, 16, 0, 4) })
            dialogBox.addView(verSpinner)
            dialogBox.addView(TextView(this).apply { text = "Mod Loader"; setPadding(0, 16, 0, 4) })
            dialogBox.addView(loaderSpinner)

            AlertDialog.Builder(this)
                .setTitle("Create New Instance")
                .setView(dialogBox)
                .setPositiveButton("Create") { _, _ ->
                    val ver = verSpinner.selectedItem.toString()
                    val loader = loaderSpinner.selectedItem.toString()
                    val arr = getInstances()
                    arr.put(JSONObject().apply {
                        put("name", nameInput.text.toString().ifBlank { "$loader $ver" })
                        put("mc", ver)
                        put("loader", loader)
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
            progressBar.visibility = View.VISIBLE
            progressBar.progress = 40
            thread {
                try {
                    val url = URL("https://api.modrinth.com/v2/search?query=${java.net.URLEncoder.encode(q, "UTF-8")}&limit=10")
                    val conn = url.openConnection() as HttpURLConnection
                    val body = conn.inputStream.bufferedReader().readText()
                    val hits = JSONObject(body).getJSONArray("hits")
                    runOnUiThread {
                        progressBar.visibility = View.GONE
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
                        progressBar.visibility = View.GONE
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
                topAccountLabel.text = "● $name"
                renderTab()
            }
        })
        box.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 20) })
        box.addView(primaryBtn("Sign in with Microsoft") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://login.live.com/")))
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
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#CBD5E1"))
            background = cardBg()
            setPadding(28, 24, 28, 24)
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
            val obj = JSONObject(safeHardwareJson())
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
