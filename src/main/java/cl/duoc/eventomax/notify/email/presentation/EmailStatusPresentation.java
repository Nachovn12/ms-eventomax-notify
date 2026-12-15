package cl.duoc.eventomax.notify.email.presentation;

import java.util.Locale;

/**
 * Tokens visuales y textos de estado alineados con {@code frontend-eventomax}
 * ({@code audit-page.css} y {@code status-filter-selector.component.css}).
 */
public record EmailStatusPresentation(
        String label,
        String accent,
        String dot,
        String softBg,
        String softBorder,
        String darkPillBg,
        String darkPillBorder,
        String darkPillText,
        String title,
        String subject,
        String message,
        String transitionNote,
        int stageIndex,
        String stageSummary) {

    public static EmailStatusPresentation of(String raw) {
        return switch (raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT)) {
            case "CONFIRMADO" -> new EmailStatusPresentation(
                    "Confirmado",
                    "#1D4ED8",
                    "#2563EB",
                    "#EFF6FF",
                    "#BFDBFE",
                    "#172554",
                    "#1E40AF",
                    "#60A5FA",
                    "Tu producción está confirmada",
                    "Producción #%d confirmada",
                    "La planificación de tu evento ha sido registrada correctamente.",
                    "",
                    1,
                    "Etapa 2 de 5");
            case "EN_MONTAJE" -> new EmailStatusPresentation(
                    "En montaje",
                    "#7E22CE",
                    "#9333EA",
                    "#F5F3FF",
                    "#DDD6FE",
                    "#2E1065",
                    "#6B21A8",
                    "#C084FC",
                    "El montaje de tu evento ha comenzado",
                    "Montaje iniciado · Producción #%d",
                    "El equipo técnico ha iniciado la etapa de montaje según la programación confirmada.",
                    "La coordinación técnica en recinto está activa. Puedes seguir los avances desde tu acceso habitual a EventoMax.",
                    2,
                    "Etapa 3 de 5");
            case "CERRADO" -> new EmailStatusPresentation(
                    "Cerrado",
                    "#047857",
                    "#059669",
                    "#ECFDF5",
                    "#A7F3D0",
                    "#064E3B",
                    "#047857",
                    "#34D399",
                    "Tu producción ha finalizado",
                    "Producción #%d cerrada",
                    "El cierre operativo de tu evento ha sido registrado correctamente.",
                    "",
                    4,
                    "Etapa 5 de 5 · Completada");
            default -> new EmailStatusPresentation(
                    "Actualizado",
                    "#334155",
                    "#64748B",
                    "#F1F5F9",
                    "#CBD5E1",
                    "#1E293B",
                    "#475569",
                    "#CBD5E1",
                    "Tu producción tiene una actualización",
                    "Actualización · Producción #%d",
                    "Se ha registrado una actualización del estado de tu producción en EventoMax.",
                    "",
                    -1,
                    "");
        };
    }
}
