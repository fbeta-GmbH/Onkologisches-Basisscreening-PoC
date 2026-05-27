package de.fbeta.oncology.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app")
public class AppProperties {
  private String fhirServerBaseUrl;
  private String publicFrontendUrl;
  private long tokenTtlMinutes = 120;
  private Epa epa = new Epa();

  public String getFhirServerBaseUrl() { return fhirServerBaseUrl; }
  public void setFhirServerBaseUrl(String fhirServerBaseUrl) { this.fhirServerBaseUrl = fhirServerBaseUrl; }
  public String getPublicFrontendUrl() { return publicFrontendUrl; }
  public void setPublicFrontendUrl(String publicFrontendUrl) { this.publicFrontendUrl = publicFrontendUrl; }
  public long getTokenTtlMinutes() { return tokenTtlMinutes; }
  public void setTokenTtlMinutes(long tokenTtlMinutes) { this.tokenTtlMinutes = tokenTtlMinutes; }
  public Epa getEpa() { return epa; }
  public void setEpa(Epa epa) { this.epa = epa; }

  public static class Epa {
    private boolean enabled = false;
    private String serviceBaseUrl;
    private String writeDocumentPath = "/documents";
    private String insurantId;
    private String documentTitlePrefix = "Onkologisches Basisscreening QuestionnaireResponse";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getServiceBaseUrl() { return serviceBaseUrl; }
    public void setServiceBaseUrl(String serviceBaseUrl) { this.serviceBaseUrl = serviceBaseUrl; }
    public String getWriteDocumentPath() { return writeDocumentPath; }
    public void setWriteDocumentPath(String writeDocumentPath) { this.writeDocumentPath = writeDocumentPath; }
    public String getInsurantId() { return insurantId; }
    public void setInsurantId(String insurantId) { this.insurantId = insurantId; }
    public String getDocumentTitlePrefix() { return documentTitlePrefix; }
    public void setDocumentTitlePrefix(String documentTitlePrefix) { this.documentTitlePrefix = documentTitlePrefix; }
  }
}
