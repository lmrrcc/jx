package jx.maven;

/** Maven configuration for one logical reference module. Bridge paths are
 * canonical project-root-relative files, never paths supplied by a request/JAR.
 * Server modules require serverBridge. Legacy client modules require browserBridge
 * and ssrBridge; shared props contracts instead require compiled browserEntry and
 * ssrEntry ES modules, each exporting clientReferences(). Choose one mechanism.
 * Entry-backed registry generation runs after the normal TeaVM build. */
public final class ReferenceModule {
    private String id;
    private String browserBridge;
    private String serverBridge;
    private String ssrBridge;
    private String browserEntry;
    private String ssrEntry;
    public String getId() { return id; }
    public void setId(String value) { id = value; }
    public String getBrowserBridge() { return browserBridge; }
    public void setBrowserBridge(String value) { browserBridge = value; }
    public String getServerBridge() { return serverBridge; }
    public void setServerBridge(String value) { serverBridge = value; }
    public String getSsrBridge() { return ssrBridge; }
    public void setSsrBridge(String value) { ssrBridge = value; }
    /** Alternative to a hand-authored bridge: a compiled TeaVM ES module exporting
     * clientReferences(). Generate the registry after these entries are built. */
    public String getBrowserEntry() { return browserEntry; }
    public void setBrowserEntry(String value) { browserEntry = value; }
    public String getSsrEntry() { return ssrEntry; }
    public void setSsrEntry(String value) { ssrEntry = value; }
}
