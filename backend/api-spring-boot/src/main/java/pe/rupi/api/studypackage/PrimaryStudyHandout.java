package pe.rupi.api.studypackage;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import pe.rupi.api.studypackage.StudyPackageModel.Unit;

/** Repaso original de Rupi, separado de las publicaciones oficiales referenciadas. */
final class PrimaryStudyHandout {
    private static final Color FOREST = new Color(0x173e30);
    private static final Color CARD_MINT = new Color(0xEAF6EE);
    private static final Color CARD_SKY = new Color(0xE8F4FA);
    private static final Color CARD_WARM = new Color(0xFFF9EC);
    private static final Color SKY = new Color(0x246a91);
    private static final Color ORANGE = new Color(0xd96b27);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, FOREST);
    private static final Font LABEL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, FOREST);
    private static final Font BODY = FontFactory.getFont(FontFactory.HELVETICA, 12, FOREST);
    private static final Font NOTE = FontFactory.getFont(FontFactory.HELVETICA, 10, FOREST);

    byte[] render(Unit unit) {
        var out = new ByteArrayOutputStream();
        var doc = new Document(PageSize.A4, 48, 48, 48, 48);
        try {
            PdfWriter.getInstance(doc, out);
            doc.addTitle("Repaso Rupi - " + unit.gradeName() + " - " + unit.areaName());
            doc.addAuthor("Rupi");
            doc.open();

            PdfPTable hero = new PdfPTable(new float[]{0.9f, 4.5f});
            hero.setWidthPercentage(100);
            hero.setSpacingAfter(10);
            PdfPCell hImg = new PdfPCell();
            hImg.setBackgroundColor(CARD_MINT);
            hImg.setBorderColor(FOREST);
            hImg.setBorderWidth(1.5f);
            hImg.setBorderWidthRight(0);
            hImg.setPadding(8);
            hImg.setVerticalAlignment(Element.ALIGN_MIDDLE);
            var exp1 = StudyPackageBuilder.loadStudyImage("explorador-1.png", 48, 48);
            if (exp1 != null) hImg.addElement(exp1);
            hero.addCell(hImg);

            PdfPCell hTxt = new PdfPCell();
            hTxt.setBackgroundColor(CARD_MINT);
            hTxt.setBorderColor(FOREST);
            hTxt.setBorderWidth(1.5f);
            hTxt.setBorderWidthLeft(0);
            hTxt.setPadding(10);
            hTxt.addElement(new Paragraph("Mi cuaderno de repaso", TITLE));
            hTxt.addElement(new Paragraph(unit.gradeName() + " · " + unit.areaName() + " · " + unit.unitTitle(), LABEL));
            hero.addCell(hTxt);
            doc.add(hero);

            PdfPTable srcCard = new PdfPTable(1);
            srcCard.setWidthPercentage(100);
            srcCard.setSpacingAfter(8);
            PdfPCell srcCell = new PdfPCell();
            srcCell.setBackgroundColor(CARD_SKY);
            srcCell.setBorderColor(SKY);
            srcCell.setBorderWidth(1f);
            srcCell.setPadding(9);
            if (!unit.stops().isEmpty()) {
                String niveles = unit.stops().stream()
                        .map(s -> "Parada " + s.sequence() + ": " + s.title())
                        .collect(java.util.stream.Collectors.joining(" · "));
                srcCell.addElement(new Paragraph("Nivel del roadmap trabajado: " + niveles, NOTE));
            }
            if (!unit.supplementaryResources().isEmpty()) {
                for (var entry : unit.supplementaryResources()) {
                    String pagesInfo = entry.suggestedPages() != null && !entry.suggestedPages().isBlank()
                            ? " (" + entry.suggestedPages() + ")"
                            : "";
                    srcCell.addElement(new Paragraph("Información tomada de la guía de estudio y del libro MINEDU: " + entry.title() + pagesInfo + ".", NOTE));
                }
            } else {
                srcCell.addElement(new Paragraph("Información tomada de la guía de estudio de la ruta \"" + unit.routeTitle() + "\".", NOTE));
            }
            srcCard.addCell(srcCell);
            doc.add(srcCard);

            para(doc, "Nombre: __________________________   Fecha: ______________", BODY);
            para(doc, "Responde estas preguntas basadas en tu guía y en el nivel del roadmap. Las respuestas están en la página final.", BODY);
            int n = 0;
            for (var stop : unit.stops()) {
                if (stop.questions().isEmpty() && stop.title() != null) {
                    addQuestionCard(doc, (++n) + ". Explica con tus palabras qué aprendiste en \"" + stop.title() + "\" [Guía: Parada " + stop.sequence() + "]", 2);
                }
                for (var q : stop.questions()) {
                    addQuestionCard(doc, (++n) + ". [Parada " + stop.sequence() + ": " + stop.title() + "] " + q.statement(), 2);
                }
            }
            for (var entry : unit.supplementaryResources()) {
                for (var exercise : entry.exercises()) {
                    String refPages = exercise.pages() != null && !exercise.pages().isBlank()
                            ? " [" + entry.title() + " · " + exercise.pages() + "]"
                            : "";
                    addQuestionCard(doc, (++n) + ". " + exercise.prompt() + refPages, 3);
                }
            }
            doc.newPage();
            PdfPTable ansHero = new PdfPTable(new float[]{0.8f, 4.6f});
            ansHero.setWidthPercentage(100);
            ansHero.setSpacingAfter(8);
            PdfPCell aImg = new PdfPCell();
            aImg.setBackgroundColor(CARD_MINT);
            aImg.setBorderColor(FOREST);
            aImg.setBorderWidth(1.2f);
            aImg.setBorderWidthRight(0);
            aImg.setPadding(8);
            aImg.setVerticalAlignment(Element.ALIGN_MIDDLE);
            var exp3 = StudyPackageBuilder.loadStudyImage("explorador-3.png", 44, 44);
            if (exp3 != null) aImg.addElement(exp3);
            ansHero.addCell(aImg);

            PdfPCell aTxt = new PdfPCell();
            aTxt.setBackgroundColor(CARD_MINT);
            aTxt.setBorderColor(FOREST);
            aTxt.setBorderWidth(1.2f);
            aTxt.setBorderWidthLeft(0);
            aTxt.setPadding(10);
            aTxt.addElement(new Paragraph("Revisamos lo aprendido", TITLE));
            ansHero.addCell(aTxt);
            doc.add(ansHero);
            para(doc, "Inténtalo antes de mirar. Compara tus respuestas con las explicaciones de la guía y del libro MINEDU.", BODY);
            n = 0;
            for (var stop : unit.stops()) {
                if (stop.questions().isEmpty() && stop.title() != null) {
                    para(doc, (++n) + ". Revisa los conceptos principales de la Parada " + stop.sequence() + " (" + stop.title() + ") en tu guía de estudio.", BODY);
                }
                for (var q : stop.questions()) {
                    String corr = q.options().stream().filter(o -> o.correct()).map(o -> o.text()).findFirst().orElse("Respuesta abierta");
                    String expl = q.explanation() != null && !q.explanation().isBlank() ? " — " + q.explanation() : "";
                    para(doc, (++n) + ". " + corr + expl, BODY);
                }
            }
            for (var entry : unit.supplementaryResources()) {
                for (var exercise : entry.exercises()) para(doc, (++n) + ". " + exercise.answer(), BODY);
            }
            para(doc, "Para seguir aprendiendo con el MINEDU", LABEL);
            para(doc, "Los libros oficiales se descargan por separado desde su repositorio. Necesitas internet para abrirlos; guárdalos antes de desconectarte.", NOTE);
            for (var entry : unit.supplementaryResources()) {
                para(doc, entry.title() + " · " + entry.year() + " · " + entry.publisher(), NOTE);
                para(doc, entry.sourceUrl(), NOTE);
                para(doc, entry.note(), NOTE);
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo preparar el repaso de Rupi", e);
        }
        return out.toByteArray();
    }

    private static void addQuestionCard(Document doc, String prompt, int lines) throws DocumentException {
        PdfPTable card = new PdfPTable(1);
        card.setWidthPercentage(100);
        card.setSpacingBefore(10);
        card.setKeepTogether(true);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(CARD_WARM);
        cell.setBorderColor(ORANGE);
        cell.setBorderWidth(1f);
        cell.setPadding(10);
        Paragraph p = new Paragraph(prompt, LABEL);
        p.setLeading(16);
        cell.addElement(p);
        for (int i = 0; i < lines; i++) {
            Paragraph line = new Paragraph("________________________________________________________", NOTE);
            line.setSpacingBefore(10);
            cell.addElement(line);
        }
        card.addCell(cell);
        doc.add(card);
    }

    private static void para(Document doc, String text, Font font) throws DocumentException {
        Paragraph p = new Paragraph(text, font);
        p.setLeading(17);
        p.setSpacingBefore(12);
        doc.add(p);
    }

    static String sources(Unit unit) {
        var html = new StringBuilder("<!doctype html><html lang=\"es\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Materiales MINEDU - Rupi</title><style>body{font:18px/1.6 system-ui;color:#173e30;background:#faf8f5;max-width:760px;margin:32px auto;padding:20px}a{color:#246a91;overflow-wrap:anywhere}li{margin:24px 0}a:focus-visible{outline:3px solid #246a91}</style><h1>Materiales del MINEDU</h1>");
        html.append("<p>").append(escape(unit.gradeName())).append(" · ").append(escape(unit.areaName())).append("</p>");
        html.append("<p>Estos enlaces necesitan internet. Abre la ficha oficial y guarda su PDF antes de desconectarte. Los libros del MINEDU no están incluidos en este ZIP.</p><p>El archivo repaso-rupi.pdf contiene ejercicios originales de Rupi y sí funciona sin conexión.</p><ul>");
        for (var entry : unit.supplementaryResources()) {
            html.append("<li><a href=\"").append(escape(entry.sourceUrl())).append("\" rel=\"noreferrer\">")
                .append(escape(entry.title())).append("</a><br>").append(escape(entry.publisher()))
                .append(" · ").append(entry.year()).append("<br>").append(escape(entry.note()))
                .append("<br>Referencia revisada: ").append(escape(entry.checkedOn())).append("</li>");
        }
        return html.append("</ul></html>").toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
