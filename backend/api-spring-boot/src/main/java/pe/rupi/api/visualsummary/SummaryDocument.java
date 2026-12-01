package pe.rupi.api.visualsummary;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
public final class SummaryDocument {
 private SummaryDocument(){}
 static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
 public static String html(SummaryService.View v){
  var d=v.content();if(d==null)throw new IllegalArgumentException();
  var b=new StringBuilder("""
   <!doctype html><html lang="es"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
   <title>Resumen visual · Rupi</title><style>
   body{font:18px/1.6 system-ui,sans-serif;background:#faf8f5;color:#173e30;margin:0;padding:24px;overflow-wrap:anywhere}
   main{max-width:850px;margin:auto}header{background:#eaf3eb;border:2px solid #31724b;border-radius:16px;padding:20px;margin:20px 0}
   .ideas,.steps{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,230px),1fr));gap:14px;padding:0}
   article,.steps li{border:2px solid #b7cbb2;border-radius:16px;padding:18px;background:white;break-inside:avoid}
   .steps{list-style:none;counter-reset:step}.steps li{counter-increment:step;background:#f2f8f1}.steps li:before{content:counter(step);display:inline-grid;place-items:center;width:32px;height:32px;margin-right:10px;border-radius:50%;background:#31724b;color:white;font-weight:800}
   h1,h2{line-height:1.3}aside{background:#fff1c7;padding:20px;border:2px solid #b98628;border-radius:16px}
   .meta{overflow-wrap:anywhere;font-size:15px}pre{white-space:pre-wrap}
   @media print{body{background:white}} </style><main>
   <p>Rupi · Copia descargada · Contenido asistido por IA</p>
   <aside id="status">Esta copia puede estar desactualizada. Cuando tengas conexión, vuelve al tema en Rupi para comprobar su versión y estado de revisión. Una retirada no borra una copia sin conexión.</aside>
   """);
  b.append("<header><p>Mi mapa de ideas · ").append(v.grade()).append(".º de primaria</p><h1>").append(escape(d.title())).append("</h1><p>").append(escape(v.area())).append(" · ").append(escape(v.topic())).append("</p></header>");
  b.append("<p>").append(escape(v.state().equals("REVISADO_DOCENTE")?"Revisado por docente":"Validación automática: puede contener errores; no sustituye la revisión docente")).append("</p>");
  b.append("<h2>Ideas principales</h2><div class='ideas'>");
  for(var section:d.concepts())b.append("<article><h2>").append(escape(section.title())).append("</h2><p>").append(escape(section.text())).append("</p></article>");
  b.append("</div>");
  b.append("<h2>Paso a paso</h2><ol class='steps'>");for(var step:d.steps())b.append("<li>").append(escape(step)).append("</li>");
  b.append("</ol><article><h2>Ejemplo explicado</h2><p>").append(escape(d.example())).append("</p></article><aside><h2>Para recordar</h2><p>").append(escape(d.remember())).append("</p></aside>");
  b.append("<p class='meta'>Tema: ").append(escape(v.topic())).append("<br>Fuente: ").append(escape(v.source())).append("<br>Versión: ").append(escape(v.version())).append("<br>Proveedor/modelo: ").append(escape(v.provider()+" / "+v.model())).append("</p></main></html>");
  return b.toString();
 }
 public static String sha(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(Exception e){throw new IllegalStateException(e);}}
}
