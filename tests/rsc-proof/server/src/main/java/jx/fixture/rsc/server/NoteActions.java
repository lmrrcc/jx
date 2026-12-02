package jx.fixture.rsc.server;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import jx.FormData;
import jx.Promise;
import jx.fixture.rsc.NoteContracts;
import jx.fixture.rsc.NoteContracts.NoteState;
import jx.fixture.rsc.NoteContracts.PreviewInput;
import jx.fixture.rsc.NoteContracts.PreviewOutput;
import jx.fixture.rsc.NoteContracts.Status;

/** Real Java application behavior. The framework host supplies a verified request context;
 * this service independently enforces action/resource ownership and optimistic versions. */
public final class NoteActions {
    private static final String SERVER_ONLY_MARKER = "JX_NOTE_SERVER_SECRET_DO_NOT_SERIALIZE";
    public record Invocation(String subject, String tenant, String action, String operation, Promise<Void> ready) {
        public Invocation {
            Objects.requireNonNull(subject); Objects.requireNonNull(tenant); Objects.requireNonNull(action);
            if (!Objects.requireNonNull(operation).matches("[a-zA-Z0-9-]{1,80}")) throw new IllegalArgumentException("Invalid operation ID");
            Objects.requireNonNull(ready);
        }
    }
    private record Note(String subject, String tenant, int version, String title) {}
    private record Remembered(String note, int version, String title, NoteState result) {}
    private final Map<String,Note> notes = new HashMap<>();
    private final Map<String,Remembered> completed = new HashMap<>();
    private int writes;
    public NoteActions() { reset(); }
    public void reset() {
        notes.clear(); completed.clear(); writes = 0;
        notes.put("alice-note", new Note("alice", "alpha", 0, "First note"));
        notes.put("bob-note", new Note("bob", "beta", 0, "First note"));
    }
    public Promise<PreviewOutput> preview(Invocation request, PreviewInput input) {
        requireAction(request, NoteContracts.PREVIEW.id());
        return request.ready().map(ignored -> {
            if (input.title().equals("fail-secret")) throw new IllegalStateException(SERVER_ONLY_MARKER);
            return new PreviewOutput(input.title().strip().toUpperCase(Locale.ROOT));
        });
    }
    public Promise<NoteState> save(Invocation request, NoteState previous, FormData fields) {
        requireAction(request, NoteContracts.SAVE.id());
        return request.ready().map(ignored -> saveReady(request, previous, fields));
    }
    private NoteState saveReady(Invocation request, NoteState previous, FormData fields) {
        String noteId = single(fields, "note"), title = single(fields, "title");
        Note current = notes.get(noteId);
        if (current == null || !current.subject().equals(request.subject()) || !current.tenant().equals(request.tenant()))
            throw new SecurityException("Note operation denied");
        // Client UI state is only an optimistic version condition. Stored owner/title/version
        // remain authoritative; a forged title/status in previous cannot overwrite the record.
        String key = request.tenant() + ":" + request.subject() + ":" + request.operation();
        Remembered old = completed.get(key);
        if (old != null) {
            if (!old.note().equals(noteId) || old.version() != previous.version() || !old.title().equals(title))
                throw new IllegalArgumentException("Operation ID was reused for another command");
            return old.result();
        }
        if (completed.size() >= 128) throw new IllegalStateException("Proof operation capacity reached");
        NoteState next;
        if (title.isBlank() || title.length() > 80 || title.indexOf('\0') >= 0)
            next = new NoteState(current.version(), current.title(), Status.INVALID);
        else if (previous.version() != current.version())
            next = new NoteState(current.version(), current.title(), Status.CONFLICT);
        else {
            current = new Note(current.subject(), current.tenant(), current.version() + 1, title.strip());
            notes.put(noteId, current); writes++;
            next = new NoteState(current.version(), current.title(), Status.SAVED);
        }
        completed.put(key, new Remembered(noteId, previous.version(), title, next));
        return next;
    }
    public int writes() { return writes; }
    private static String single(FormData fields, String name) {
        var values = fields.getAll(name);
        if (values.size() != 1) throw new IllegalArgumentException("Expected one " + name + " field");
        return values.getFirst();
    }
    private static void requireAction(Invocation request, String id) {
        if (!request.action().equals(id) || !(request.subject().equals("alice") && request.tenant().equals("alpha")
                || request.subject().equals("bob") && request.tenant().equals("beta")))
            throw new SecurityException("Action invocation denied");
    }
}
