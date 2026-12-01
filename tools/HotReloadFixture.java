import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Populate an owned counter test copy with 100 distinct Java/JX component types. */
public final class HotReloadFixture {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Usage: java tools/HotReloadFixture.java <owned-test-project>");
        Path project = Path.of(args[0]).toRealPath();
        Path owner = Path.of(".cache/hot-reload").toRealPath();
        if (!project.getParent().equals(owner)) throw new IllegalArgumentException("Fixture must be a direct child of " + owner);
        Path sources = project.resolve("src/main/jx/jx/example/counter");
        if (!Files.isRegularFile(sources.resolve("App.jx"))) throw new IllegalArgumentException("Expected a copied counter fixture");
        StringBuilder app = new StringBuilder("""
                package jx.example.counter;
                import jx.*;
                @Component public final class App {
                    public static View render() {
                        return <main><h1>{"Revision 0"}</h1>
                """);
        for (int index = 0; index < 100; index++) {
            String name = "Item" + index;
            Files.writeString(sources.resolve(name + ".jx"), """
                    package jx.example.counter;
                    import jx.*;
                    @Component public final class %s {
                        public static View render() {
                            var value = Hooks.useState(0);
                            return <button aria-label="Counter %d" onClick={event -> value.update(previous -> previous + 1)}>
                                {"Counter %d: " + value.value()}
                            </button>;
                        }
                    }
                    """.formatted(name, index, index), StandardOpenOption.CREATE_NEW);
            app.append('<').append(name).append(" key=\"item-").append(index).append("\" />\n");
        }
        app.append("</main>;\n}\n}\n");
        Files.writeString(sources.resolve("App.jx"), app);
    }
}
