package pe.rupi.mobile.ui.components

import android.graphics.Typeface
import android.text.TextPaint
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.MetricAffectingSpan

/** Texto del tutor ya sin marcas: la negrita queda como rangos [start, end) sobre `text`. */
data class ChatText(val text: String, val bold: List<IntRange>)

object ChatFormat {
 /**
  * Rupi escribe `**palabra**` para resaltar y guiones para listas (igual que en la web). Aquí se quitan
  * las marcas y se anotan los rangos en negrita; una marca sin cerrar se deja como texto normal.
  */
 fun parse(raw: String): ChatText {
  val out = StringBuilder()
  val bold = mutableListOf<IntRange>()
  val lines = raw.trim().lines()
  lines.forEachIndexed { index, original ->
   var line = original
   val trimmed = line.trimStart()
   if (trimmed.startsWith("- ") || trimmed.startsWith("* ") && !trimmed.startsWith("**")) {
    line = "• " + trimmed.substring(2)
   }
   var cursor = 0
   while (cursor < line.length) {
    val open = line.indexOf("**", cursor)
    val close = if (open >= 0) line.indexOf("**", open + 2) else -1
    if (open < 0 || close < 0) {
     out.append(line, cursor, line.length)
     break
    }
    out.append(line, cursor, open)
    val start = out.length
    out.append(line, open + 2, close)
    if (out.length > start) bold.add(start until out.length)
    cursor = close + 2
   }
   if (index < lines.lastIndex) out.append('\n')
  }
  return ChatText(out.toString(), bold)
 }

 /** Aplica una fuente concreta (la negrita de Nunito de la app) a un tramo del texto. */
 private class FontSpan(private val font: Typeface) : MetricAffectingSpan() {
  override fun updateDrawState(paint: TextPaint) { paint.typeface = font }
  override fun updateMeasureState(paint: TextPaint) { paint.typeface = font }
 }

 fun toSpannable(raw: String, boldFont: Typeface): CharSequence {
  val parsed = parse(raw)
  return SpannableStringBuilder(parsed.text).also { builder ->
   parsed.bold.forEach { range ->
    builder.setSpan(FontSpan(boldFont), range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
   }
  }
 }
}
