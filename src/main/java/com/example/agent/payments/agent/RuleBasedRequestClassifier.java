package com.example.agent.payments.agent;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Profile("!llm")
public class RuleBasedRequestClassifier implements RequestClassifier {

    private static final Pattern ORDER_ID = Pattern.compile("(ORD-\\d+)", Pattern.CASE_INSENSITIVE);

    @Override
    public ClassificationResult classify(String userMessage) {
        String message = userMessage == null ? "" : userMessage.toLowerCase(Locale.ROOT);
        String orderId = extractOrderId(userMessage);

        if (containsAny(message, "refund", "money back", "chargeback", "charged twice")) {
            return new ClassificationResult(RequestIntent.REFUND_REQUEST, orderId);
        }
        if (containsAny(message, "status", "where is", "track", "payment")) {
            return new ClassificationResult(RequestIntent.ORDER_STATUS, orderId);
        }
        return new ClassificationResult(RequestIntent.UNKNOWN, orderId);
    }

    private String extractOrderId(String userMessage) {
        if (userMessage == null) {
            return null;
        }
        Matcher matcher = ORDER_ID.matcher(userMessage);
        if (matcher.find()) {
            return matcher.group(1).toUpperCase(Locale.ROOT);
        }
        return null;
    }

    private boolean containsAny(String message, String... needles) {
        for (String needle : needles) {
            if (message.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
