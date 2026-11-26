package jx.maven;

/** Maven configuration for one logical reference module. Bridge paths are
 * canonical project-root-relative files, never paths supplied by a request/JAR.
 * Server modules require serverBridge; client modules require browserBridge and
 * ssrBridge. These adapters export a framework-owned named runtime object. */
public final class ReferenceModule {
    private String id;
    private String browserBridge;
    private String serverBridge;
    private String ssrBridge;
    public String getId() { return id; }
    public void setId(String value) { id = value; }
    public String getBrowserBridge() { return browserBridge; }
    public void setBrowserBridge(String value) { browserBridge = value; }
    public String getServerBridge() { return serverBridge; }
    public void setServerBridge(String value) { serverBridge = value; }
    public String getSsrBridge() { return ssrBridge; }
    public void setSsrBridge(String value) { ssrBridge = value; }
}
