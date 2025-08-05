package com.resume_screener.service;

import com.resume_screener.ai.OllamaClient;
import com.resume_screener.dto.ResumeScreeningResponse;
import com.resume_screener.parser.ResumeParser;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeScreeningService {

    public ResumeScreeningResponse screen(MultipartFile file, String jobDescription) throws Exception {
        String resumeText = ResumeParser.extractText(file);
        String modelResponse = OllamaClient.sendToModel(resumeText, jobDescription);
        return OllamaClient.parseJsonResponse(modelResponse);
    }
}
