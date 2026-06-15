package de.fbeta.oncology.controller;

import de.fbeta.oncology.dto.PublicFormResponse;
import de.fbeta.oncology.dto.SubmitFormResponse;
import de.fbeta.oncology.service.PublicFormService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/public/forms")
public class PublicFormController {
  private final PublicFormService publicFormService;

  public PublicFormController(PublicFormService publicFormService) {
    this.publicFormService = publicFormService;
  }

  @GetMapping("/{token}")
  public PublicFormResponse open(@PathVariable("token") String token) {
    return publicFormService.open(token);
  }

  @PostMapping("/{token}/submit")
  public SubmitFormResponse submit(@PathVariable("token") String token, @RequestBody Map<String, Object> payload) {
    return publicFormService.submit(token, payload);
  }
}
