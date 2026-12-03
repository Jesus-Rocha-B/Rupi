package pe.rupi.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import pe.rupi.mobile.R
import pe.rupi.mobile.RupiUi
import pe.rupi.mobile.data.local.OfflinePackage

/**
 * Lee una guía de la Mochila dentro de Rupi y sin internet: una pestaña por PDF (guía de estudio, repaso Rupi),
 * una página a la vez con botones grandes y tres niveles de zoom. Usa el lector de PDF que trae Android.
 */
class OfflineGuideActivity : Activity() {
    private var guide: OfflinePackage? = null
    private var docIndex = 0
    private var page = 0
    private var zoomLevel = 0
    private var renderer: PdfRenderer? = null
    private var descriptor: ParcelFileDescriptor? = null
    private var bitmap: Bitmap? = null
    private lateinit var pageImage: ImageView
    private lateinit var pageLabel: TextView
    private lateinit var prev: Button
    private lateinit var next: Button
    private lateinit var zoomOut: Button
    private lateinit var zoomIn: Button
    private lateinit var tabs: LinearLayout
    private lateinit var vertical: ScrollView
    private lateinit var horizontal: HorizontalScrollView
    private fun dp(v: Int) = RupiUi.dp(this, v)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        guide = (application as pe.rupi.mobile.RupiApplication).container.offlinePackages.find(id)
        val current = guide ?: run {
            Toast.makeText(this, "No encontramos esta guía. Descárgala otra vez desde la Mochila.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        docIndex = (state?.getInt("doc") ?: 0).coerceIn(0, current.documents.lastIndex)
        page = state?.getInt("page") ?: 0
        zoomLevel = state?.getInt("zoom") ?: 0
        build(current)
        openDocument(keepPage = true)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("doc", docIndex); out.putInt("page", page); out.putInt("zoom", zoomLevel)
    }

    override fun onDestroy() {
        closeDocument()
        super.onDestroy()
    }

    private fun build(current: OfflinePackage) {
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RupiUi.PAPER)
        }
        screen.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(6))
        }
        header.addView(Button(this).apply {
            text = iconText(context, R.drawable.ic_arrow_left, RupiUi.FOREST, "Volver", 18)
            contentDescription = "Volver"
            isAllCaps = false
            textSize = 15f
            typeface = RupiUi.fontExtraBold(context)
            setTextColor(RupiUi.FOREST)
            stateListAnimator = null
            background = RupiUi.tactile(context, RupiUi.Kind.MINT)
            minHeight = dp(48)
            setPadding(dp(14), 0, dp(16), dp(4))
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(-2, -2))
        header.addView(OfflineLook.label(this, current.title, 20f, RupiUi.FOREST, RupiUi.fontExtraBold(this)).apply {
            setPadding(0, dp(10), 0, 0)
        })
        if (current.routeTitle.isNotBlank()) {
            header.addView(OfflineLook.label(this, current.routeTitle, 14f, RupiUi.LEAF, RupiUi.fontBold(this)))
        }
        tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        screen.addView(header, LinearLayout.LayoutParams(-1, -2))

        // La página va en un marco que se desplaza en las dos direcciones cuando se acerca con el zoom.
        pageImage = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_START
            setBackgroundColor(Color.WHITE)
        }
        horizontal = HorizontalScrollView(this).apply {
            isFillViewport = true
            addView(pageImage, FrameLayout.LayoutParams(-2, -2))
        }
        vertical = ScrollView(this).apply {
            isFillViewport = true
            setPadding(dp(12), dp(4), dp(12), dp(8))
            clipToPadding = false
            addView(horizontal, FrameLayout.LayoutParams(-1, -2))
        }
        screen.addView(vertical, LinearLayout.LayoutParams(-1, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = LeaderboardLook.solidBox(context, RupiUi.CARD_SURFACE, RupiUi.LINE, RupiUi.LINE, 0, 0)
        }
        prev = barButton(R.drawable.ic_chevron_left, "Página anterior", RupiUi.Kind.CREAM) { turn(-1) }
        zoomOut = barButton(R.drawable.ic_zoom_out, "Alejar", RupiUi.Kind.MINT) { zoom(-1) }
        pageLabel = OfflineLook.label(this, "", 15f, RupiUi.FOREST, RupiUi.fontExtraBold(this)).apply {
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        zoomIn = barButton(R.drawable.ic_zoom_in, "Acercar", RupiUi.Kind.MINT) { zoom(1) }
        next = barButton(R.drawable.ic_chevron_right, "Página siguiente", RupiUi.Kind.SUN) { turn(1) }
        bar.addView(prev, LinearLayout.LayoutParams(dp(56), dp(56)))
        bar.addView(zoomOut, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginStart = dp(8) })
        bar.addView(pageLabel, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(zoomIn, LinearLayout.LayoutParams(dp(52), dp(52)).apply { marginEnd = dp(8) })
        bar.addView(next, LinearLayout.LayoutParams(dp(56), dp(56)))
        screen.addView(bar, LinearLayout.LayoutParams(-1, -2))
        setContentView(screen)
        drawTabs(current)
    }

    private fun barButton(icon: Int, label: String, kind: RupiUi.Kind, action: () -> Unit) = Button(this).apply {
        text = iconText(context, icon, kind.text, "", 24)
        contentDescription = label
        stateListAnimator = null
        background = RupiUi.tactile(context, kind)
        setPadding(0, 0, 0, dp(4))
        minWidth = 0
        minimumWidth = 0
        setOnClickListener { action() }
    }

    private fun drawTabs(current: OfflinePackage) {
        tabs.removeAllViews()
        current.documents.forEachIndexed { i, doc ->
            val selected = i == docIndex
            tabs.addView(Button(this).apply {
                text = iconText(context, if (i == 0) R.drawable.ic_book else R.drawable.ic_star, RupiUi.FOREST, doc.label, 18)
                contentDescription = doc.label + if (selected) ", abierto" else ""
                isAllCaps = false
                textSize = 15f
                typeface = RupiUi.fontExtraBold(context)
                setTextColor(RupiUi.FOREST)
                stateListAnimator = null
                background = if (selected) OfflineLook.pressable(context, Color.WHITE, RupiUi.FOREST, RupiUi.FOREST, 14, 4)
                    else OfflineLook.pressable(context, OfflineLook.SWITCH_BG, OfflineLook.SWITCH_LINE, OfflineLook.SWITCH_LINE, 14, 3)
                minHeight = dp(48)
                setPadding(dp(14), 0, dp(14), dp(4))
                setOnClickListener {
                    if (docIndex != i) {
                        docIndex = i
                        page = 0
                        drawTabs(current)
                        openDocument(keepPage = false)
                    }
                }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
    }

    private fun openDocument(keepPage: Boolean) {
        closeDocument()
        val doc = guide?.documents?.getOrNull(docIndex) ?: return
        try {
            descriptor = ParcelFileDescriptor.open(doc.file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor!!)
        } catch (e: Exception) {
            closeDocument()
            pageLabel.text = ""
            Toast.makeText(this, "No pudimos abrir «${doc.label}». Descarga la guía otra vez.", Toast.LENGTH_LONG).show()
            return
        }
        if (!keepPage) page = 0
        // Se espera al primer dibujo para conocer el ancho disponible.
        vertical.post { renderPage() }
    }

    private fun closeDocument() {
        runCatching { renderer?.close() }
        runCatching { descriptor?.close() }
        renderer = null
        descriptor = null
    }

    private fun turn(delta: Int) {
        val count = renderer?.pageCount ?: return
        val target = (page + delta).coerceIn(0, count - 1)
        if (target == page) return
        page = target
        renderPage()
        vertical.scrollTo(0, 0)
        horizontal.scrollTo(0, 0)
    }

    private fun zoom(delta: Int) {
        val target = (zoomLevel + delta).coerceIn(0, ZOOMS.lastIndex)
        if (target == zoomLevel) return
        zoomLevel = target
        renderPage()
    }

    private fun renderPage() {
        val pdf = renderer ?: return
        if (pdf.pageCount == 0) return
        page = page.coerceIn(0, pdf.pageCount - 1)
        val available = (vertical.width - vertical.paddingLeft - vertical.paddingRight).takeIf { it > 0 }
            ?: (resources.displayMetrics.widthPixels - dp(24))
        pdf.openPage(page).use { pdfPage ->
            val width = (available * ZOOMS[zoomLevel]).toInt().coerceAtMost(MAX_SIDE)
            val height = (width.toFloat() * pdfPage.height / pdfPage.width).toInt().coerceIn(1, MAX_SIDE)
            val next = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            next.eraseColor(Color.WHITE)
            pdfPage.render(next, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            pageImage.setImageBitmap(next)
            pageImage.layoutParams = FrameLayout.LayoutParams(width, height)
            bitmap?.recycle()
            bitmap = next
        }
        val label = guide?.documents?.getOrNull(docIndex)?.label.orEmpty()
        pageLabel.text = "Página ${page + 1} de ${pdf.pageCount}"
        pageImage.contentDescription = "$label, página ${page + 1} de ${pdf.pageCount}"
        prev.isEnabled = page > 0
        next.isEnabled = page < pdf.pageCount - 1
        zoomOut.isEnabled = zoomLevel > 0
        zoomIn.isEnabled = zoomLevel < ZOOMS.lastIndex
        listOf(prev, next, zoomOut, zoomIn).forEach { it.alpha = if (it.isEnabled) 1f else .45f }
    }

    companion object {
        private const val EXTRA_ID = "guide"
        private val ZOOMS = floatArrayOf(1f, 1.5f, 2f)
        private const val MAX_SIDE = 4096

        fun open(context: Context, id: String) {
            context.startActivity(Intent(context, OfflineGuideActivity::class.java).putExtra(EXTRA_ID, id))
        }
    }
}
