package com.smartinventory.master.service;

import java.util.ArrayList;
import java.util.List;

final class AttributeLabels {

    private AttributeLabels() {
    }

    static List<String> normalize(List<String> raw) {
        if (raw == null) {
            throw MasterRules.invalid();
        }
        List<String> labels = new ArrayList<>();
        boolean gap = false;
        for (String value : raw) {
            String label = MasterRules.trim(value);
            if (label.isEmpty()) {
                gap = true;
                continue;
            }
            if (gap || label.length() > 120) {
                throw MasterRules.invalid();
            }
            labels.add(label);
        }
        if (labels.isEmpty() || labels.size() > 10) {
            throw MasterRules.invalid();
        }
        return List.copyOf(labels);
    }
}
