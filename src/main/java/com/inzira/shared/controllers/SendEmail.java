package com.inzira.shared.controllers;

import java.io.IOException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sendgrid.*;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;

@RestController
@RequestMapping("/api/email")
public class SendEmail {
    @GetMapping("/send")
    public static void main(String[] args) throws IOException {
    Email from = new Email("inziraticket@gmail.com");
    String subject = "Sending with SendGrid is Fun";
    Email to = new Email("gabvladimirbrenn@gmail.com");
    Content content = new Content("text/plain", "and easy to do anywhere, even with Java");
    Mail mail = new Mail(from, subject, to, content);

    // Retrieve SendGrid API key from application.properties
    String apiKey = System.getProperty("app.mail.sendgrid.api-key");
    if (apiKey == null || apiKey.isEmpty()) {
        throw new IllegalStateException("SendGrid API key not found. Please set 'app.mail.sendgrid.api-key' in application.properties.");
    }
    SendGrid sg = new SendGrid(apiKey);
    // uncomment the above line if you are sending mail using a regional EU subuser
    Request request = new Request();
    try {
      request.setMethod(Method.POST);
      request.setEndpoint("mail/send");
      request.setBody(mail.build());
      Response response = sg.api(request);
      System.out.println(response.getStatusCode());
      System.out.println(response.getBody());
      System.out.println(response.getHeaders());
    } catch (IOException ex) {
      throw ex;
    }
  }
}
