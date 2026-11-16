package com.autoservice.parts.dto.response;

import com.autoservice.common.model.PartCategory;
import com.autoservice.common.model.PartGroup;

import java.util.Arrays;
import java.util.List;

public record PartGroupResponse(PartGroup group, String label, List<Category> categories) {

    public static List<PartGroupResponse> all() {
        return Arrays.stream(PartGroup.values())
                .map(group -> new PartGroupResponse(group, group.label(), Arrays.stream(PartCategory.values())
                        .filter(category -> category.group() == group)
                        .map(category -> new Category(category, category.label()))
                        .toList()))
                .toList();
    }

    public record Category(PartCategory code, String label) {
    }
}
