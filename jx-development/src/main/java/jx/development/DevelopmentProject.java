package jx.development;

import java.io.*;
import java.nio.file.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/** Read-only Maven project discovery shared by editor adapters. Literal
 * jx.webModule/serverModule/contractModule properties select a full-stack root;
 * discovery does not evaluate Maven, execute wrappers, or resolve dependencies. */
public record DevelopmentProject(Path module, Path launchModule) {
    public DevelopmentProject {
        module = module.toAbsolutePath().normalize();
        launchModule = launchModule.toAbsolutePath().normalize();
    }
    /** Find the nearest module and an ancestor that explicitly coordinates it.
     * Throws IOException for missing or malformed POMs and unsupported dynamic
     * module properties; editors must not silently launch a different module. */
    public static DevelopmentProject discover(Path source) throws IOException {
        Path module = source.toAbsolutePath().normalize();
        if (!Files.isDirectory(module)) module = module.getParent();
        while (module != null && !Files.isRegularFile(module.resolve("pom.xml"))) module = module.getParent();
        if (module == null) throw new IOException("No pom.xml was found for the active source");
        module = module.toRealPath();
        for (Path ancestor = module; ancestor != null; ancestor = ancestor.getParent()) {
            Path pom = ancestor.resolve("pom.xml");
            if (!Files.isRegularFile(pom)) continue;
            Element project = parse(pom);
            Element properties = child(project, "properties");
            String web = text(properties, "jx.webModule");
            if (web.isEmpty()) continue;
            if (!"pom".equals(text(project, "packaging"))
                    || text(properties, "jx.serverModule").isEmpty() || text(properties, "jx.contractModule").isEmpty())
                throw new IOException("A development coordinator requires pom packaging and all three JX module properties");
            if (web.contains("${")) throw new IOException("Editor module discovery requires a literal jx.webModule path");
            Path frontend = ancestor.resolve(web).normalize();
            if (!frontend.startsWith(ancestor) || frontend.equals(ancestor) || !Files.isRegularFile(frontend.resolve("pom.xml")))
                throw new IOException("jx.webModule must select a child Maven module");
            frontend = frontend.toRealPath();
            if (!frontend.startsWith(ancestor)) throw new IOException("jx.webModule cannot escape its coordinator");
            if (module.equals(ancestor)) return new DevelopmentProject(frontend, ancestor);
            if (frontend.equals(module)) return new DevelopmentProject(module, ancestor);
        }
        return new DevelopmentProject(module, module);
    }
    private static Element parse(Path path) throws IOException {
        if (Files.size(path) > 256 * 1024) throw new IOException("Editor POM discovery is limited to 256 KiB");
        try (InputStream stream = Files.newInputStream(path)) {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setExpandEntityReferences(false); factory.setXIncludeAware(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
                @Override public void error(org.xml.sax.SAXParseException failure) throws org.xml.sax.SAXException { throw failure; }
                @Override public void fatalError(org.xml.sax.SAXParseException failure) throws org.xml.sax.SAXException { throw failure; }
            });
            Element result = builder.parse(stream).getDocumentElement();
            if (!"project".equals(result.getTagName())) throw new IOException("Expected a Maven project");
            return result;
        } catch (javax.xml.parsers.ParserConfigurationException | org.xml.sax.SAXException failure) {
            throw new IOException("Cannot inspect Maven POM: " + path, failure);
        }
    }
    private static Element child(Element parent, String name) {
        if (parent != null) for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling())
            if (node instanceof Element element && element.getTagName().equals(name)) return element;
        return null;
    }
    private static String text(Element parent, String name) {
        Element element = child(parent, name); return element == null ? "" : element.getTextContent().trim();
    }
}
