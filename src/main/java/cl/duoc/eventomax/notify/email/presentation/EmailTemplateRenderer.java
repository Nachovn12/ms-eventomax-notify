package cl.duoc.eventomax.notify.email.presentation;

/**
 * Propuesta C — Event Management (EventoMax Enterprise Operations Email).
 * Pure renderer: no I/O, SMTP, clocks, database or business-state transitions.
 */
public final class EmailTemplateRenderer {
    private static final String[] STAGES = {"Solicitud", "Confirmación", "Montaje", "Ejecución", "Cierre"};

    public record RenderedEmail(String subject, String plain, String html) { }

    public RenderedEmail render(EmailPresentationModel m) {
        var s = m.status();
        String reference = "Producción #" + m.folio();
        String referenceUpper = "PRODUCCIÓN #" + m.folio();
        String message = s.message() + (m.verifiedPdf()
                ? " Adjuntamos el Acta de Cierre Empresarial en formato PDF." : "");
        String cta = m.verifiedPdf() ? "Ver producción y acta" : "Consultar producción";
        String access = m.portalLink().map(url -> cta + ": " + url)
                .orElse("Puedes consultar el seguimiento completo desde tu acceso habitual a EventoMax.");

        StringBuilder plainBuilder = new StringBuilder();
        plainBuilder.append("EventoMax · ").append(reference).append("\n")
                .append("Estado: ").append(s.label()).append("\n")
                .append(s.title()).append("\n\n")
                .append(message).append("\n\n")
                .append("Producción: ").append(m.name()).append("\n")
                .append("Fecha y hora: ").append(m.scheduledAt()).append("\n")
                .append("Recinto: ").append(m.location());
        if (s.stageIndex() >= 0) {
            plainBuilder.append("\nCiclo de producción: ").append(s.stageSummary())
                    .append(" (Solicitud > Confirmación > Montaje > Ejecución > Cierre)");
        }
        if (m.verifiedPdf()) {
            plainBuilder.append("\nDocumento adjunto: Acta de Cierre Empresarial · PDF adjunto (")
                    .append(m.attachmentFileName()).append(")");
        } else if (s.transitionNote() != null && !s.transitionNote().isBlank()) {
            plainBuilder.append("\nNota operativa: ").append(s.transitionNote());
        }
        plainBuilder.append("\n\n").append(access)
                .append("\n\nEventoMax · Gestión y producción de eventos\n")
                .append("Mensaje automático · ").append(reference);
        String plain = plainBuilder.toString();

        String preheader = s.title() + " · " + reference
                + (m.verifiedPdf() ? " · Acta de Cierre Empresarial PDF adjunta." : " · " + m.scheduledAt());

        String brandHeader = m.logoAvailable()
                ? "<img class=\"emx-logo\" src=\"cid:eventomax-logo\" alt=\"EventoMax\" width=\"144\" height=\"48\" "
                  + "style=\"display:block;border:0;outline:none;text-decoration:none;width:144px;height:48px;max-width:100%;"
                  + "font-family:'Segoe UI',Arial,Helvetica,sans-serif;font-size:18px;font-weight:700;color:#0F223B;\">"
                : "<span style=\"font-family:'Segoe UI',Arial,Helvetica,sans-serif;font-size:19px;font-weight:700;"
                  + "letter-spacing:-0.02em;color:#0F223B;\">EventoMax</span>";

        String dateBlockHtml = m.hasStructuredDate()
                ? "<p class=\"emx-date-main\" style=\"margin:0 0 4px;font-size:26px;line-height:30px;font-weight:800;letter-spacing:-0.02em;color:#0F223B;\">"
                  + escape(m.scheduledDay()) + " " + escape(m.scheduledMonthUpper())
                  + " <span class=\"emx-muted\" style=\"font-size:15px;font-weight:600;color:#64748B;\">" + escape(m.scheduledYear()) + "</span></p>"
                  + "<p style=\"margin:0;font-size:14px;line-height:20px;font-weight:600;color:" + s.accent() + ";\">"
                  + escape(m.scheduledTimeLabel()) + "</p>"
                : "<p class=\"emx-val\" style=\"margin:0;font-size:15px;line-height:22px;font-weight:600;color:#0F172A;\">"
                  + escape(m.scheduledAt()) + "</p>";

        String stepperSection = s.stageIndex() >= 0
                ? "<tr><td class=\"emx-pad\" style=\"padding:20px 28px 22px;\">"
                  + "<p class=\"emx-lbl\" style=\"margin:0 0 10px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:#64748B;\">"
                  + "Ciclo de producci&oacute;n &middot; <span style=\"color:" + s.accent() + ";\">" + escape(s.stageSummary()) + "</span></p>"
                  + renderStepper(s.stageIndex(), s.accent(), s.dot())
                  + "</td></tr>"
                : "";

        String stateCalloutSection = "";
        if (m.verifiedPdf()) {
            stateCalloutSection = "<tr><td class=\"emx-pad\" style=\"padding:0 28px 24px;\">"
                    + "<table role=\"presentation\" class=\"emx-doc-card\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" bgcolor=\"#ECFDF5\" "
                    + "style=\"width:100%;table-layout:fixed;border-collapse:separate;background-color:#ECFDF5;border:1px solid #A7F3D0;border-left:4px solid #059669;border-radius:6px;\">"
                    + "<tr><td style=\"padding:16px 18px;\">"
                    + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"width:100%;border-collapse:collapse;\">"
                    + "<tr>"
                    + "<td width=\"46\" valign=\"top\" style=\"width:46px;padding:2px 14px 0 0;\">"
                    + "<table role=\"presentation\" width=\"44\" cellpadding=\"0\" cellspacing=\"0\" bgcolor=\"#047857\" "
                    + "style=\"width:44px;border-collapse:separate;background-color:#047857;border-radius:6px;\">"
                    + "<tr><td align=\"center\" style=\"padding:9px 0;font-family:'Segoe UI',Arial,Helvetica,sans-serif;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.06em;color:#FFFFFF;\">PDF</td></tr>"
                    + "</table></td>"
                    + "<td valign=\"top\" style=\"word-wrap:break-word;overflow-wrap:anywhere;\">"
                    + "<p style=\"margin:0 0 2px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:#047857;\">Documento adjunto verificado</p>"
                    + "<p class=\"emx-doc-title\" style=\"margin:0 0 3px;font-size:15px;line-height:21px;font-weight:700;color:#0F172A;\">Acta de Cierre Empresarial</p>"
                    + "<p class=\"emx-doc-file\" style=\"margin:0;font-size:13px;line-height:18px;font-family:Consolas,'Courier New',monospace;color:#065F46;word-break:break-all;overflow-wrap:anywhere;\">"
                    + escape(m.attachmentFileName()) + "</p>"
                    + "</td></tr></table></td></tr></table></td></tr>";
        } else if (s.transitionNote() != null && !s.transitionNote().isBlank()) {
            stateCalloutSection = "<tr><td class=\"emx-pad\" style=\"padding:0 28px 24px;\">"
                    + "<table role=\"presentation\" class=\"emx-note-card\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" bgcolor=\"" + s.softBg() + "\" "
                    + "style=\"width:100%;table-layout:fixed;border-collapse:separate;background-color:" + s.softBg()
                    + ";border:1px solid " + s.softBorder() + ";border-left:4px solid " + s.dot() + ";border-radius:6px;\">"
                    + "<tr><td style=\"padding:14px 18px;word-wrap:break-word;overflow-wrap:anywhere;\">"
                    + "<p style=\"margin:0 0 3px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:" + s.accent() + ";\">Etapa operativa activa</p>"
                    + "<p class=\"emx-note-txt\" style=\"margin:0;font-size:13px;line-height:20px;color:#334155;\">"
                    + escape(s.transitionNote()) + "</p>"
                    + "</td></tr></table></td></tr>";
        }

        String portalBlock = m.portalLink().map(url ->
                "<tr><td class=\"emx-pad\" style=\"padding:0 28px 24px;\">"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"border-collapse:separate;\">"
                + "<tr><td align=\"center\" bgcolor=\"#2563EB\" style=\"background-color:#2563EB;border-radius:6px;\">"
                + "<a href=\"" + escape(url) + "\" style=\"display:inline-block;padding:12px 22px;"
                + "font-family:'Segoe UI',Arial,Helvetica,sans-serif;font-size:14px;line-height:20px;"
                + "font-weight:600;color:#FFFFFF;text-decoration:none;\">"
                + escape(cta) + "</a></td></tr></table></td></tr>"
        ).orElse("");

        String footerAccessLine = m.portalLink().isPresent()
                ? ""
                : "<p class=\"emx-footer-strong\" style=\"margin:0 0 6px;font-size:13px;line-height:19px;color:#475569;\">"
                  + escape(access) + "</p>";

        String html = """
                <!doctype html>
                <html lang="es-CL">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <meta name="color-scheme" content="light dark">
                <meta name="supported-color-schemes" content="light dark">
                <title>%s</title>
                <style>
                @media only screen and (max-width:560px){
                  .emx-outer{padding:12px 8px !important;}
                  .emx-pad{padding-left:18px !important;padding-right:18px !important;}
                  .emx-h1{font-size:21px !important;line-height:28px !important;}
                  .emx-logo{width:126px !important;height:42px !important;}
                  .emx-split-l,.emx-split-r{display:block !important;width:100%% !important;border-right:none !important;padding-left:0 !important;padding-right:0 !important;}
                  .emx-split-l{padding-bottom:16px !important;border-bottom:1px solid #E2E8F0 !important;}
                  .emx-split-r{padding-top:16px !important;}
                  .emx-step-lbl{font-size:9px !important;line-height:12px !important;}
                }
                @media (prefers-color-scheme:dark){
                  body,.emx-bg{background-color:#0B1220 !important;}
                  .emx-card{background-color:#111827 !important;border-color:#1F2937 !important;}
                  .emx-header{background-color:#FFFFFF !important;}
                  .emx-band{border-bottom-color:#1F2937 !important;}
                  .emx-split-l{border-color:#1F2937 !important;}
                  .emx-prod,.emx-val,.emx-date-main{color:#F8FAFC !important;}
                  .emx-lbl,.emx-muted,.emx-footer-strong{color:#94A3B8 !important;}
                  .emx-step-done{color:#CBD5E1 !important;}
                  .emx-step-todo{color:#64748B !important;}
                  .emx-footer{background-color:#0F172A !important;border-top-color:#1F2937 !important;}
                  .emx-doc-card{background-color:#064E3B !important;border-color:#047857 !important;}
                  .emx-doc-title{color:#F8FAFC !important;}
                  .emx-doc-file{color:#A7F3D0 !important;}
                  .emx-note-card{background-color:#1E1B4B !important;border-color:#4C1D95 !important;}
                  .emx-note-txt{color:#E2E8F0 !important;}
                }
                </style>
                </head>
                <body class="emx-bg" style="margin:0;padding:0;background-color:#E2E8F0;color:#0F172A;font-family:'Segoe UI',Arial,Helvetica,sans-serif;-webkit-text-size-adjust:100%%;-ms-text-size-adjust:100%%;">
                <div style="display:none!important;visibility:hidden;mso-hide:all;font-size:1px;line-height:1px;max-height:0;max-width:0;opacity:0;overflow:hidden;">%s</div>
                <table role="presentation" class="emx-bg" width="100%%" cellpadding="0" cellspacing="0" bgcolor="#E2E8F0" style="width:100%%;background-color:#E2E8F0;border-collapse:collapse;">
                  <tr>
                    <td align="center" class="emx-outer" style="padding:28px 16px;">
                      <!--[if mso]><table role="presentation" width="620" cellpadding="0" cellspacing="0" align="center"><tr><td><![endif]-->
                      <table role="presentation" class="emx-card" width="100%%" cellpadding="0" cellspacing="0" bgcolor="#FFFFFF" style="width:100%%;max-width:620px;table-layout:fixed;background-color:#FFFFFF;border:1px solid #CBD5E1;border-radius:10px;border-collapse:separate;overflow:hidden;">
                        <tr>
                          <td class="emx-header emx-pad" bgcolor="#FFFFFF" style="padding:16px 28px;background-color:#FFFFFF;">
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="width:100%%;border-collapse:collapse;">
                              <tr>
                                <td align="left" valign="middle">%s</td>
                                <td align="right" valign="middle" style="padding-left:12px;white-space:nowrap;font-size:12px;line-height:16px;font-weight:700;letter-spacing:0.04em;color:#475569;">%s</td>
                              </tr>
                            </table>
                          </td>
                        </tr>
                        <tr>
                          <td class="emx-pad" bgcolor="#0F223B" style="padding:26px 28px 28px;background-color:#0F223B;color:#FFFFFF;">
                            <table role="presentation" cellpadding="0" cellspacing="0" style="border-collapse:separate;margin:0 0 14px;">
                              <tr>
                                <td bgcolor="%s" style="padding:4px 12px;background-color:%s;border:1px solid %s;border-radius:999px;">
                                  <span style="font-size:11px;line-height:15px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;color:%s;">&#9679;&nbsp; %s</span>
                                </td>
                              </tr>
                            </table>
                            <h1 class="emx-h1" style="margin:0 0 8px;font-size:25px;line-height:32px;font-weight:700;letter-spacing:-0.015em;color:#FFFFFF;">%s</h1>
                            <p style="margin:0;font-size:14px;line-height:22px;color:#CBD5E1;">%s</p>
                          </td>
                        </tr>
                        <tr>
                          <td class="emx-band emx-pad" style="padding:22px 28px 18px;border-bottom:1px solid #E2E8F0;word-wrap:break-word;overflow-wrap:anywhere;word-break:break-word;">
                            <p class="emx-lbl" style="margin:0 0 4px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:#64748B;">Producci&oacute;n</p>
                            <p class="emx-prod" style="margin:0;font-size:20px;line-height:27px;font-weight:700;color:#0F172A;word-wrap:break-word;overflow-wrap:anywhere;word-break:break-word;">%s</p>
                          </td>
                        </tr>
                        <tr>
                          <td class="emx-band emx-pad" style="padding:22px 28px;border-bottom:1px solid #E2E8F0;">
                            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="width:100%%;table-layout:fixed;border-collapse:collapse;">
                              <tr>
                                <td class="emx-split-l" width="44%%" valign="top" style="width:44%%;padding:0 20px 0 0;border-right:1px solid #E2E8F0;word-wrap:break-word;overflow-wrap:anywhere;">
                                  <p class="emx-lbl" style="margin:0 0 6px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:#64748B;">Fecha y horario</p>
                                  %s
                                </td>
                                <td class="emx-split-r" width="56%%" valign="top" style="width:56%%;padding:0 0 0 20px;word-wrap:break-word;overflow-wrap:anywhere;word-break:break-word;">
                                  <p class="emx-lbl" style="margin:0 0 6px;font-size:11px;line-height:14px;font-weight:700;letter-spacing:0.07em;text-transform:uppercase;color:#64748B;">Recinto y ubicaci&oacute;n</p>
                                  <p class="emx-val" style="margin:0;font-size:15px;line-height:22px;font-weight:600;color:#0F172A;word-wrap:break-word;overflow-wrap:anywhere;word-break:break-word;">%s</p>
                                </td>
                              </tr>
                            </table>
                          </td>
                        </tr>
                        %s
                        %s
                        %s
                        <tr>
                          <td class="emx-footer emx-pad" bgcolor="#F8FAFC" style="padding:18px 28px;background-color:#F8FAFC;border-top:1px solid #E2E8F0;">
                            %s
                            <p class="emx-muted" style="margin:0;font-size:12px;line-height:18px;color:#64748B;"><strong>EventoMax</strong> &middot; Gesti&oacute;n y producci&oacute;n de eventos &middot; %s &middot; Mensaje autom&aacute;tico</p>
                          </td>
                        </tr>
                      </table>
                      <!--[if mso]></td></tr></table><![endif]-->
                    </td>
                  </tr>
                </table>
                </body>
                </html>
                """.formatted(
                escape("EventoMax · " + s.subject().formatted(m.folio())),
                escape(preheader),
                brandHeader,
                escape(referenceUpper),
                s.darkPillBg(),
                s.darkPillBg(),
                s.darkPillBorder(),
                s.darkPillText(),
                escape(s.label()),
                escape(s.title()),
                escape(message),
                escape(m.name()),
                dateBlockHtml,
                escape(m.location()),
                stepperSection,
                stateCalloutSection,
                portalBlock,
                footerAccessLine,
                escape(reference)
        );
        return new RenderedEmail("EventoMax · " + s.subject().formatted(m.folio()), plain, html);
    }

    private String renderStepper(int activeIdx, String accent, String dot) {
        StringBuilder sb = new StringBuilder();
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"width:100%;table-layout:fixed;border-collapse:collapse;\"><tr>");
        for (int i = 0; i < STAGES.length; i++) {
            boolean done = i < activeIdx;
            boolean curr = i == activeIdx;
            String barColor = (done || curr) ? dot : "#E2E8F0";
            String txtColor = curr ? accent : (done ? "#334155" : "#94A3B8");
            String cls = curr ? "emx-step-lbl" : (done ? "emx-step-lbl emx-step-done" : "emx-step-lbl emx-step-todo");
            String fw = curr ? "700" : (done ? "600" : "400");
            String marker = curr ? "&#9679;" : (done ? "&#10003;" : "&#9675;");
            sb.append("<td width=\"20%\" valign=\"top\" style=\"width:20%;padding:0 2px;\">")
                    .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"width:100%;border-collapse:collapse;\">")
                    .append("<tr><td height=\"4\" bgcolor=\"").append(barColor)
                    .append("\" style=\"height:4px;line-height:4px;font-size:1px;background-color:").append(barColor)
                    .append(";border-radius:2px;\">&nbsp;</td></tr>")
                    .append("<tr><td align=\"center\" class=\"").append(cls)
                    .append("\" style=\"padding:7px 1px 0;font-family:'Segoe UI',Arial,Helvetica,sans-serif;font-size:11px;line-height:14px;font-weight:")
                    .append(fw).append(";color:").append(txtColor).append(";word-break:break-word;\">")
                    .append(marker).append(" ").append(escape(STAGES[i])).append("</td></tr>")
                    .append("</table></td>");
        }
        sb.append("</tr></table>");
        return sb.toString();
    }

    public static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
