package com.example.bfhl.service;
import com.example.bfhl.config.AppConfig;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.io.FileWriter;
import java.io.IOException;
// import java.net.http.HttpHeaders;
import java.util.HashMap;
import java.util.Map;
@Service
public class WebhookService implements ApplicationRunner {
    private final AppConfig cfg;
    private final RestTemplate rest;
    public WebhookService(AppConfig cfg) {
        this.cfg = cfg;
        this.rest = new RestTemplate();
    }
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class GenerateWebhookResponse {
        @JsonProperty("webhook")
        public String webhook;
        @JsonProperty("accessToken")
        public String accessToken;
    }
    @Override
    public void run(ApplicationArguments args) {
        System.out.println("Starting generateWebhook call...");
        GenerateWebhookResponse resp = generateWebhook();
        if (resp == null) {
            System.err.println("generateWebhook failed or returned null.");
            return;
        }
        System.out.println("Webhook URL: " + resp.webhook);
        System.out.println("accessToken: " + (resp.accessToken != null ? "[REDACTED]" : "null"));
        saveToFile(cfg.outputFile, "webhook=" + resp.webhook + "\naccessToken=" + resp.accessToken);
        String questionLink = questionUrlFromRegNo(cfg.regNo);
        System.out.println("Derived question link: " + questionLink);
        String finalQuery ="SELECT d.DEPARTMENT_NAME, AVG(DATEDIFF(YEAR,e.DOB,GETDATE())) AS AVERAGE_AGE, STRING_AGG(emp_name,', ') AS EMPLOYEE_LIST FROM (SELECT e.DEPARTMENT, CONCAT(e.FIRST_NAME,' ',e.LAST_NAME) AS emp_name, ROW_NUMBER() OVER (PARTITION BY e.DEPARTMENT ORDER BY e.FIRST_NAME,e.LAST_NAME) AS rn FROM EMPLOYEE e JOIN PAYMENTS p ON e.EMP_ID=p.EMP_ID WHERE p.AMOUNT>70000) x JOIN DEPARTMENT d ON x.DEPARTMENT=d.DEPARTMENT_ID WHERE x.rn<=10 GROUP BY d.DEPARTMENT_ID,d.DEPARTMENT_NAME ORDER BY d.DEPARTMENT_ID DESC;";
        boolean ok = postFinalQuery(resp.webhook, resp.accessToken, finalQuery);
        System.out.println("Final query posted: " + ok);
    }
    private GenerateWebhookResponse generateWebhook() {
        String url = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";
        Map<String, String> body = new HashMap<>();
        body.put("name", cfg.name);
        body.put("regNo", cfg.regNo);
        body.put("email", cfg.email);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> req = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<GenerateWebhookResponse> resp = rest.postForEntity(url, req, GenerateWebhookResponse.class);
            return resp.getBody();
        } catch (Exception e) {
            System.err.println("Error calling generateWebhook: " + e.getMessage());
            return null;
        }
    }
    private boolean postFinalQuery(String webhookUrl, String accessToken, String finalQuery) {
        if (webhookUrl == null) return false;
        Map<String, String> payload = new HashMap<>();
        payload.put("finalQuery", finalQuery);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (accessToken != null && !accessToken.isBlank()) {
            headers.set("Authorization", accessToken);
        }
        HttpEntity<Map<String, String>> req = new HttpEntity<>(payload, headers);
        try {
            ResponseEntity<String> resp = rest.postForEntity(webhookUrl, req, String.class);
            System.out.println("POST webhook status: " + resp.getStatusCode());
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            System.err.println("Error posting final query: " + e.getMessage());
            return false;
        }
    }
    private String questionUrlFromRegNo(String regNo) {
        if (regNo == null) return "<unknown>";
        String digits = regNo.replaceAll("\\D", "");
        if (digits.length() >= 2) digits = digits.substring(digits.length() - 2);
        else if (digits.length() == 1) digits = digits;
        else digits = regNo.substring(Math.max(0, regNo.length()-2));
        try {
            int val = Integer.parseInt(digits);
            if (val % 2 == 1) {
                return "https://drive.google.com/file/d/1LAPx2to9zmN5NDY0tkMrJRnVXf1guNr/view?usp=sharing";
            } else {
                return "https://drive.google.com/file/d/1b0p5C-6fUrUQglJVaWWAAB3P12IfoBCH/view?usp=sharing";
            }
        } catch (NumberFormatException e) {
            char c = regNo.charAt(regNo.length()-1);
            if (Character.isDigit(c) && ((c - '0') % 2 == 1)) {
                return "https://drive.google.com/file/d/1LAPx2to9zmN5NDY0tkMrJRnVXf1guNr/view?usp=sharing";
            } else {
                return "https://drive.google.com/file/d/1b0p5C-6fUrUQglJVaWWAAB3P12IfoBCH/view?usp=sharing";
            }
        }
    }
    private void saveToFile(String path, String content) {
        try (FileWriter fw = new FileWriter(path)) {
            fw.write(content);
            System.out.println("Saved: " + path);
        } catch (IOException e) {
            System.err.println("File write error: " + e.getMessage());
        }
    }
}
