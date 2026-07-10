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
  private IsikDocumentExchange isikDocumentExchange = new IsikDocumentExchange();
  private MirthIntegration mirthIntegration = new MirthIntegration();
  private MirthExport mirthExport = new MirthExport();

  public String getFhirServerBaseUrl() { return fhirServerBaseUrl; }
  public void setFhirServerBaseUrl(String fhirServerBaseUrl) { this.fhirServerBaseUrl = fhirServerBaseUrl; }
  public String getPublicFrontendUrl() { return publicFrontendUrl; }
  public void setPublicFrontendUrl(String publicFrontendUrl) { this.publicFrontendUrl = publicFrontendUrl; }
  public long getTokenTtlMinutes() { return tokenTtlMinutes; }
  public void setTokenTtlMinutes(long tokenTtlMinutes) { this.tokenTtlMinutes = tokenTtlMinutes; }
  public Epa getEpa() { return epa; }
  public void setEpa(Epa epa) { this.epa = epa; }
  public IsikDocumentExchange getIsikDocumentExchange() { return isikDocumentExchange; }
  public void setIsikDocumentExchange(IsikDocumentExchange isikDocumentExchange) { this.isikDocumentExchange = isikDocumentExchange; }
  public MirthIntegration getMirthIntegration() { return mirthIntegration; }
  public void setMirthIntegration(MirthIntegration mirthIntegration) { this.mirthIntegration = mirthIntegration; }
  public MirthExport getMirthExport() { return mirthExport; }
  public void setMirthExport(MirthExport mirthExport) { this.mirthExport = mirthExport; }

  public static class MirthIntegration {
    private boolean enabled = false;
    private String sharedSecret = "";
    private String patientIdentifierSystem = "https://example.org/kis/patient-id";
    private String encounterIdentifierSystem = "https://example.org/kis/encounter-id";
    private String defaultAssigningAuthority = "KIS";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getSharedSecret() { return sharedSecret; }
    public void setSharedSecret(String sharedSecret) { this.sharedSecret = sharedSecret; }
    public String getPatientIdentifierSystem() { return patientIdentifierSystem; }
    public void setPatientIdentifierSystem(String patientIdentifierSystem) { this.patientIdentifierSystem = patientIdentifierSystem; }
    public String getEncounterIdentifierSystem() { return encounterIdentifierSystem; }
    public void setEncounterIdentifierSystem(String encounterIdentifierSystem) { this.encounterIdentifierSystem = encounterIdentifierSystem; }
    public String getDefaultAssigningAuthority() { return defaultAssigningAuthority; }
    public void setDefaultAssigningAuthority(String defaultAssigningAuthority) { this.defaultAssigningAuthority = defaultAssigningAuthority; }
  }

  public static class MirthExport {
    private boolean enabled = false;
    private String endpointUrl = "";
    private int connectTimeoutSeconds = 5;
    private int readTimeoutSeconds = 15;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getEndpointUrl() { return endpointUrl; }
    public void setEndpointUrl(String endpointUrl) { this.endpointUrl = endpointUrl; }
    public int getConnectTimeoutSeconds() { return connectTimeoutSeconds; }
    public void setConnectTimeoutSeconds(int connectTimeoutSeconds) { this.connectTimeoutSeconds = connectTimeoutSeconds; }
    public int getReadTimeoutSeconds() { return readTimeoutSeconds; }
    public void setReadTimeoutSeconds(int readTimeoutSeconds) { this.readTimeoutSeconds = readTimeoutSeconds; }
  }

  public static class Epa {
    private boolean enabled = false;
    private String serviceBaseUrl;
    private String writeDocumentPath = "/documents";
    private String insurantId;
    private String documentTitlePrefix = "Onkologisches Basisscreening PDF-Bericht";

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
  public static class IsikDocumentExchange {
    private boolean enabled = false;
    private String serverBaseUrl;
    private String documentTitlePrefix = "Onkologisches Basisscreening";
    private String masterIdentifierSystem = "urn:ietf:rfc:3986";
    private String documentTypeText = "Onkologisches Basisscreening";
    private String documentCategoryText = "Befundbericht";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getServerBaseUrl() { return serverBaseUrl; }
    public void setServerBaseUrl(String serverBaseUrl) { this.serverBaseUrl = serverBaseUrl; }
    public String getDocumentTitlePrefix() { return documentTitlePrefix; }
    public void setDocumentTitlePrefix(String documentTitlePrefix) { this.documentTitlePrefix = documentTitlePrefix; }
    public String getMasterIdentifierSystem() { return masterIdentifierSystem; }
    public void setMasterIdentifierSystem(String masterIdentifierSystem) { this.masterIdentifierSystem = masterIdentifierSystem; }
    public String getDocumentTypeText() { return documentTypeText; }
    public void setDocumentTypeText(String documentTypeText) { this.documentTypeText = documentTypeText; }
    public String getDocumentCategoryText() { return documentCategoryText; }
    public void setDocumentCategoryText(String documentCategoryText) { this.documentCategoryText = documentCategoryText; }
  }
}
