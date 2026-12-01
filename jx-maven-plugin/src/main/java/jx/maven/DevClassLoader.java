package jx.maven;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.*;
import org.teavm.model.ReferenceCache;
import org.teavm.parsing.resource.ResourceProvider;
import org.teavm.parsing.resource.ResourceBytecodeClassHolderSource;
import org.teavm.parsing.substitution.DefaultSubstituteClassNameMapping;
import org.teavm.parsing.substitution.SubstituteClassNameMapping;

/** Keeps TeaVM's logical resource names and substitution bytecode dates consistent.
 * Class loading itself is unchanged; only resource lookup follows TeaVM's public mapping. */
final class DevClassLoader extends URLClassLoader {
    private final ResourceProvider resources;
    private final ResourceBytecodeClassHolderSource classes;
    private final SubstituteClassNameMapping mapping;
    private final Map<String, String> aliases = new HashMap<>();

    DevClassLoader(List<Path> classpath) throws IOException {
        super(urls(classpath), DevWorker.class.getClassLoader());
        resources = ResourceProvider.ofClassPath(classpath.stream().map(Path::toFile).toList());
        classes = new ResourceBytecodeClassHolderSource(resources, new ReferenceCache());
        mapping = DefaultSubstituteClassNameMapping.createWithSPI(this);
    }
    private static URL[] urls(List<Path> paths) throws IOException {
        URL[] urls = new URL[paths.size()];
        for (int i = 0; i < urls.length; i++) urls[i] = paths.get(i).toUri().toURL();
        return urls;
    }
    private String resource(String name) {
        if (mapping == null || !name.endsWith(".class")) return name;
        return aliases.computeIfAbsent(name, path -> {
            String original = path.substring(0, path.length() - 6).replace('/', '.');
            String substitute = mapping.originalToSubstitute(classes, original);
            return substitute == null ? path : substitute.replace('.', '/') + ".class";
        });
    }
    @Override public URL getResource(String name) { return super.getResource(resource(name)); }
    @Override public Enumeration<URL> getResources(String name) throws IOException { return super.getResources(resource(name)); }
    @Override public void close() throws IOException {
        try { resources.close(); } finally { super.close(); }
    }
}
