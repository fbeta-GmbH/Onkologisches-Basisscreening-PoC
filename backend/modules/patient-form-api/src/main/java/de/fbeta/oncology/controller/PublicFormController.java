package de.fbeta.oncology.controller;

import de.fbeta.oncology.dto.PublicFormResponse;
import de.fbeta.oncology.dto.SubmitFormResponse;
import de.fbeta.oncology.service.PublicFormService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/public/forms")
public class PublicFormController {
  private static final Logger log = LoggerFactory.getLogger(PublicFormController.class);
  private final PublicFormService publicFormService;

  public PublicFormController(PublicFormService publicFormService) {
    this.publicFormService = publicFormService;
  }

  @GetMapping("/{token}")
  public PublicFormResponse open(@PathVariable("token") String token) {
    log.info("GET /api/public/forms/{token} tokenPresent={}", token != null && !token.isBlank());
    return publicFormService.open(token);
  }

  @PostMapping("/{token}/submit")
  public SubmitFormResponse submit(@PathVariable("token") String token, @RequestBody Map<String, Object> payload) {
    log.info("POST /api/public/forms/{token}/submit tokenPresent={} payloadKeys={}", token != null && !token.isBlank(), payload == null ? 0 : payload.size());
    return publicFormService.submit(token, payload);
  }
}
