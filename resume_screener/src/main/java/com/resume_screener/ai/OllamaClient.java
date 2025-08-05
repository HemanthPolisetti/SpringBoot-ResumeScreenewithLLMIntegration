package com.resume_screener.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resume_screener.dto.ResumeScreeningResponse;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class OllamaClient {
    private static final ObjectMapper mapper = new ObjectMapper();
    private static final HttpClient client = HttpClient.newHttpClient();

    public static String sendToModel(String resume, String jobDescription) throws Exception {
            String prompt = """
            You are an AI resume screening assistant.

            Compare the candidate's resume with the job description below. Respond ONLY in JSON with the following structure:

            {
            "matchScore": 0-100,                         // An integer score
            "summary": "1-paragraph summary",            // Plain English summary
            "suggestions": [                             // Max 3 clear, actionable suggestions
                "Begin each suggestion with a verb",
                "Be specific and helpful",
                "Avoid vague nouns like 'AWS'"
            ],
            "resultStatus": "Good to Apply" | "Needs Improvements"
            }

            Rules:
            - If matchScore >= 80, resultStatus = "Good to Apply"
            - If matchScore < 80, resultStatus = "Needs Improvements" with up to 3 suggestions
            - Don't return raw skill names as suggestions (e.g., "AWS")
            - Instead say: "Gain hands-on experience with AWS and highlight it in resume"
            - Each suggestion must be a complete, helpful sentence

            Resume:
            %s

            Job Description:
            %s
            """.formatted(resume, jobDescription);



        String bodyJson = mapper.writeValueAsString(new PromptRequest("resume-screener:latest", prompt, true));

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:11434/api/generate"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
            .build();

        HttpResponse<java.io.InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

        StringBuilder responseCollector = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // Each line is a small JSON chunk like {"response": "some text", "done": false}
                try {
                    JsonNode node = mapper.readTree(line);
                    if (node.has("response")) {
                        responseCollector.append(node.get("response").asText());
                    }
                    if (node.has("done") && node.get("done").asBoolean()) {
                        break;
                    }
                } catch (Exception e) {
                    // Skip malformed chunks
                    System.err.println("Skipping invalid chunk: " + line);
                }
            }
        }

        String finalRawResponse = responseCollector.toString();
        System.out.println("Full collected response: " + finalRawResponse);
        return finalRawResponse;
    }

    public static ResumeScreeningResponse parseJsonResponse(String rawJson) throws Exception {
        // Step 1: Extract JSON substring from the raw output
        int start = rawJson.indexOf('{');
        int end = rawJson.lastIndexOf('}');

        if (start == -1 || end == -1 || start > end) {
            throw new IllegalArgumentException("Invalid JSON response: " + rawJson);
        }

        String cleanJson = rawJson.substring(start, end + 1);
        JsonNode node = mapper.readTree(cleanJson);

        // Step 2: Handle matchScore (camelCase or snake_case)
        int matchScore = node.has("matchScore") ? node.get("matchScore").asInt() :
                         node.has("match_score") ? node.get("match_score").asInt() : 0;

        // Step 3: Summary
        String summary = node.has("summary") ? node.get("summary").asText() : "";

        // Step 4: Suggestions (fallback to missing_skills if suggestions not available)
        List<String> suggestions = List.of();
        if (node.has("suggestions")) {
            suggestions = mapper.convertValue(
                node.get("suggestions"),
                mapper.getTypeFactory().constructCollectionType(List.class, String.class)
            );
        } else if (node.has("missing_skills")) {
            suggestions = mapper.convertValue(
                node.get("missing_skills"),
                mapper.getTypeFactory().constructCollectionType(List.class, String.class)
            );
        }
        // Step 5: Result status
        String resultStatus;
            if (node.has("resultStatus")) {
                resultStatus = node.get("resultStatus").asText();
            } else if (matchScore >= 80) {
                resultStatus = "Good to Apply";
            } else if (matchScore >= 60) {
                resultStatus = "You can try! Improvements might help";
            } else {
                resultStatus = "Not a good fit";
            }


        return new ResumeScreeningResponse(matchScore, summary, suggestions,resultStatus);
    }

    // DTO to build prompt request
    static class PromptRequest {
        public String model;
        public String prompt;
        public boolean stream;

        public PromptRequest(String model, String prompt, boolean stream) {
            this.model = model;
            this.prompt = prompt;
            this.stream = stream;
        }
    }
}
