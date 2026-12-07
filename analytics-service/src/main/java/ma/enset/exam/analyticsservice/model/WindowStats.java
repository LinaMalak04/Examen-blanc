package ma.enset.exam.analyticsservice.model;

/** Statistiques d'une fenetre de 5 secondes telles qu'envoyees au frontend. */
public record WindowStats(long start, long end, long count, double total) {}
