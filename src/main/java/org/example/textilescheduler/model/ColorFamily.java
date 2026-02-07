package org.example.textilescheduler.model;


public enum ColorFamily {
    WHITE_PASTEL(1),
    LIGHT(2),
    MEDIUM(3),
    DARK(4),
    BLACK_DEEP(5);

    private final int rank; // Helps in calculating "Light -> Dark" flow [cite: 42]

    ColorFamily(int rank) { this.rank = rank; }
    public int getRank() { return rank; }
}
