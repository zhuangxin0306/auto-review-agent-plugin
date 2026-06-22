package com.wordker.auditagent.sdk.prompt;

import java.util.Map;

public class PromptRenderer {
    public String render(String template, Map<String, String> variables) {
        String rendered = template != null ? template : "";
        if (variables == null || variables.isEmpty()) {
            return rendered;
        }
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}",
                    entry.getValue() != null ? entry.getValue() : "");
        }
        return rendered;
    }
}
