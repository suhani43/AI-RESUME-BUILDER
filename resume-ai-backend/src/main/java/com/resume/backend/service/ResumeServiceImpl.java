package com.resume.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.json.JSONObject;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

@Service
public class ResumeServiceImpl implements ResumeService {

    private ChatClient chatClient;

    public ResumeServiceImpl(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    @Override
    public   Map<String, Object> generateResumeResponse(String userResumeDescription) throws IOException {

        String promptString = this.loadPromptFromFile("resume_prompt.txt");
        String promptContent = this.putValuesToTemplate(promptString, Map.of(
                "userDescription", userResumeDescription
        ));
        Prompt prompt = new Prompt(promptContent);
        String response = chatClient.prompt(prompt).call().content();
        Map<String, Object> stringObjectMap = parseMultipleResponses(response);
        //modify :
        return stringObjectMap;
    }


    String loadPromptFromFile(String filename) throws IOException {
        Path path = new ClassPathResource(filename).getFile().toPath();
        return Files.readString(path);
    }

    String putValuesToTemplate(String template, Map<String, String> values) {
        for (Map.Entry<String, String> entry : values.entrySet()) {

            template = template.replace("{{" + entry.getKey() + "}}", entry.getValue());

        }
        return template;
    }


    public static Map<String, Object> parseMultipleResponses(String response) {
        Map<String, Object> jsonResponse = new HashMap<>();

        // Gemini doesn't use <think> tags, but we keep this safely intact just in case
        int thinkStart = response.indexOf("<think>");
        int thinkEnd = response.indexOf("</think>");
        if (thinkStart != -1 && thinkEnd != -1) {
            String thinkContent = response.substring(thinkStart + 7, thinkEnd).trim();
            jsonResponse.put("think", thinkContent);
        } else {
            jsonResponse.put("think", null); 
        }

        // Bulletproof JSON extraction for Gemini
        try {
            String jsonContent = response.trim();
            
            // Check if Gemini wrapped it in markdown code blocks
            if (jsonContent.contains("```json")) {
                int jsonStart = jsonContent.indexOf("```json") + 7;
                int jsonEnd = jsonContent.lastIndexOf("```");
                jsonContent = jsonContent.substring(jsonStart, jsonEnd).trim();
            } else if (jsonContent.contains("```")) {
                int jsonStart = jsonContent.indexOf("```") + 3;
                int jsonEnd = jsonContent.lastIndexOf("```");
                jsonContent = jsonContent.substring(jsonStart, jsonEnd).trim();
            } else {
                // If no markdown, find the raw JSON brackets
                int firstBrace = jsonContent.indexOf("{");
                int lastBrace = jsonContent.lastIndexOf("}");
                if (firstBrace != -1 && lastBrace != -1) {
                    jsonContent = jsonContent.substring(firstBrace, lastBrace + 1);
                }
            }

            // Convert JSON string to Map using Jackson
            ObjectMapper objectMapper = new ObjectMapper();
            Map<String, Object> dataContent = objectMapper.readValue(jsonContent, Map.class);
            jsonResponse.put("data", dataContent);
            
        } catch (Exception e) {
            jsonResponse.put("data", null);
            System.err.println("Invalid JSON format in the response: " + e.getMessage());
            System.err.println("Raw Gemini Output was: \n" + response);
        }

        return jsonResponse;
    }
}


