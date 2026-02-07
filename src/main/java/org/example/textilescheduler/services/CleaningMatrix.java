package org.example.textilescheduler.services;


import org.example.textilescheduler.model.ColorFamily;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class CleaningMatrix {
    private final Map<String, Integer> matrix = new HashMap<>();

    public CleaningMatrix() {
        // Forward Progression (Light to Dark)
        setTransition(ColorFamily.WHITE_PASTEL, ColorFamily.LIGHT, 10);
        setTransition(ColorFamily.LIGHT, ColorFamily.MEDIUM, 10);
        setTransition(ColorFamily.MEDIUM, ColorFamily.DARK, 15);
        setTransition(ColorFamily.DARK, ColorFamily.BLACK_DEEP, 15);

        // Reverse Progression (Dark to Light)
        setTransition(ColorFamily.BLACK_DEEP, ColorFamily.DARK, 30);
        setTransition(ColorFamily.DARK, ColorFamily.MEDIUM, 25);
        setTransition(ColorFamily.MEDIUM, ColorFamily.LIGHT, 20);
        setTransition(ColorFamily.LIGHT, ColorFamily.WHITE_PASTEL, 45);

        // Explicit Document Rules
        setTransition(ColorFamily.DARK, ColorFamily.LIGHT, 45); // Added per source

        // Extreme Jump
        setTransition(ColorFamily.WHITE_PASTEL, ColorFamily.BLACK_DEEP, 60);
        setTransition(ColorFamily.BLACK_DEEP, ColorFamily.WHITE_PASTEL, 60);
    }

    public int getCleaningTime(ColorFamily from, ColorFamily to) {
        if (from == null) return 0; // First order of the day
        if (from == to) return 10;  // NON-NEGOTIABLE: Similar shades = 10 min
        return matrix.getOrDefault(from.name() + "->" + to.name(), 30);
    }

    private void setTransition(ColorFamily from, ColorFamily to, int minutes) {
        matrix.put(from.name() + "->" + to.name(), minutes);
    }

}