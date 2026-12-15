package cl.duoc.eventomax.notify.email.presentation;

import cl.duoc.eventomax.notify.messaging.email.EmailProductionStatusPayload;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

/** Visible data only: no recipient, organizer identity, trace, document UUID or storage key. */
public record EmailPresentationModel(
        long folio,
        String name,
        String scheduledAt,
        String scheduledDay,
        String scheduledMonthUpper,
        String scheduledYear,
        String scheduledTimeLabel,
        String location,
        EmailStatusPresentation status,
        boolean verifiedPdf,
        String attachmentFileName,
        boolean logoAvailable,
        Optional<String> portalLink) {

    private static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
    private static final ZoneOffset CLST_OFFSET = ZoneOffset.ofHours(-3);
    private static final ZoneOffset CLT_OFFSET = ZoneOffset.ofHours(-4);
    private static final Locale ES_CL = Locale.forLanguageTag("es-CL");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM uuuu · HH:mm", ES_CL);
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd", ES_CL);
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMM", ES_CL);
    private static final DateTimeFormatter YEAR_FMT = DateTimeFormatter.ofPattern("uuuu", ES_CL);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", ES_CL);

    public static EmailPresentationModel from(EmailProductionStatusPayload p, boolean verifiedPdf,
                                              boolean logo, Optional<String> link) {
        if (p.productionId() == null || p.productionId() < 1) throw new IllegalArgumentException("INVALID_PRODUCTION_FOLIO");
        boolean closed = "CERRADO".equalsIgnoreCase(p.status() == null ? "" : p.status().trim());
        if (closed != verifiedPdf) throw new IllegalArgumentException("VERIFIED_CLOSURE_REQUIRED");

        Optional<ZonedDateTime> parsed = parseSantiago(p.scheduledAt());
        String combinedDate = parsed.map(EmailPresentationModel::formatSantiago).orElse("Fecha no disponible");
        String day = parsed.map(DAY_FMT::format).orElse("");
        String month = parsed.map(z -> normalizeMonthAbbr(MONTH_FMT.format(z))).orElse("");
        String year = parsed.map(YEAR_FMT::format).orElse("");
        String time = parsed.map(z -> TIME_FMT.format(z) + " " + tzLabel(z.getOffset())).orElse("");
        String fileName = verifiedPdf ? "Acta-Cierre-Produccion-" + p.productionId() + ".pdf" : "";

        return new EmailPresentationModel(
                p.productionId(),
                text(p.productionName(), "Nombre no disponible"),
                combinedDate,
                day,
                month,
                year,
                time,
                text(p.location(), "Recinto no disponible"),
                EmailStatusPresentation.of(p.status()),
                verifiedPdf,
                fileName,
                logo,
                link);
    }

    public boolean hasStructuredDate() {
        return scheduledDay != null && !scheduledDay.isBlank()
                && scheduledMonthUpper != null && !scheduledMonthUpper.isBlank();
    }

    static String text(String raw, String fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        StringBuilder result = new StringBuilder();
        raw.codePoints().filter(c -> !Character.isISOControl(c) && c != 0x202E && c != 0x202D)
                .forEach(result::appendCodePoint);
        return result.toString().trim().isEmpty() ? fallback : result.toString().trim();
    }

    /**
     * Formatea {@code scheduledAt} en hora oficial de Chile continental ({@code America/Santiago})
     * con resolución estacional dinámica (CLST UTC-3 en verano, CLT UTC-4 en invierno).
     */
    static String date(String raw) {
        return parseSantiago(raw).map(EmailPresentationModel::formatSantiago).orElse("Fecha no disponible");
    }

    private static Optional<ZonedDateTime> parseSantiago(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String trimmed = raw.trim();
        try {
            return Optional.of(OffsetDateTime.parse(trimmed).atZoneSameInstant(SANTIAGO));
        } catch (DateTimeParseException ignored) { }
        try {
            return Optional.of(LocalDateTime.parse(trimmed).atZone(SANTIAGO));
        } catch (DateTimeParseException ignored) {
            return Optional.empty();
        }
    }

    private static String formatSantiago(ZonedDateTime zoned) {
        return DATE.format(zoned) + " " + tzLabel(zoned.getOffset());
    }

    private static String tzLabel(ZoneOffset offset) {
        if (CLST_OFFSET.equals(offset)) return "CLST (UTC-3)";
        if (CLT_OFFSET.equals(offset)) return "CLT (UTC-4)";
        return "America/Santiago (UTC" + offset + ")";
    }

    private static String normalizeMonthAbbr(String rawMonth) {
        return rawMonth.replace(".", "").trim().toUpperCase(ES_CL);
    }
}
