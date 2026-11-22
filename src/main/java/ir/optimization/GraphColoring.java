package ir.optimization;

import ir.operand.Temp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class GraphColoring {
    public Map<Temp, Integer> build(Map<Temp, Set<Temp>> graph) {
        Map<Temp, Integer> coloring = new HashMap<>();
        for (Map.Entry<Temp, Set<Temp>> entry : graph.entrySet()) {
            Set<Integer> neighborColors = new HashSet<>();
            Temp temp = entry.getKey();
            Set<Temp> neighbors = entry.getValue();
            int color = 0;
            Integer neighborColor = 0;
            for (Temp neighbor : neighbors) {
                neighborColor = coloring.get(neighbor);
                if (neighborColor != null) neighborColors.add(neighborColor);
            }
            while (neighborColors.contains(color)) color++;
            coloring.put(temp, color);
        }
        return coloring;
    }
}
