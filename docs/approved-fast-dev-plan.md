# JX: reload veloce, starter Vite + React e onboarding Spring

## Obiettivo e ordine

Consegnare nell’ordine:

1. Reload veloce con conservazione dello stato dei componenti funzionali.
2. Copia letterale dell’esempio **Vite + React classico, tag `v7.2.2`**.
3. Generazione Maven e configurazione automatica.
4. Avvio unico frontend/backend Spring.
5. Integrazione IntelliJ, VS Code e TurboJ.
6. Gate finale di parità R-31.

R-27–30 mantengono i lavori aperti, ma non bloccano questa sequenza. Conservazione avanzata dello stato dei veri componenti a classe rimandata. Java 25, TeaVM 0.16.0 e il build Maven di produzione restano invariati.

## 1. Reload veloce — HR-01–06

**Misurazione iniziale.** Misurare Counter, Todo e fixture da 100 componenti: cinque modifiche di riscaldamento, poi almeno 30 per categoria. Separare avvio a freddo e aggiornamenti caldi; registrare rilevamento, attesa, compilazione, bundling, pubblicazione, ripristino e aggiornamento visibile. Correlare revisioni e conferme del browser senza sottrarre orologi di processi diversi.

**CSS senza compilazione.** Introdurre aggiornamenti delle risorse separati dalle generazioni Java. Caricare il nuovo stylesheet prima di rimuovere quello precedente; nessuna cattura dello stato, compilazione o sostituzione della root React. Gestire import CSS e risorse relative. File mancanti o aggiornamenti falliti conservano l’ultima versione valida e mostrano l’errore. Modifiche a HTML, bootstrap o vendor seguono un percorso esplicito di ricaricamento.

**Compilatore persistente.** Aggiungere un worker JVM dedicato, avviato da `jx:dev` con il JDK del progetto:

- Maven risolve configurazione, moduli, classpath e strumenti una volta all’avvio.
- Il coordinatore comunica con il worker attraverso messaggi JSON tipizzati e delimitati su stdin/stdout; log su stderr.
- Ogni richiesta e risultato porta revisione del workspace e impronta della configurazione.
- Una compilazione attiva e una revisione pendente sostituibile; risultati superati non vengono pubblicati.
- Riutilizzare `JavaCompiler` e file manager, creando un nuovo task per compilazione. Inizialmente ricompilare l’intero modulo interessato, evitando un grafo incrementale incompleto.
- Unificare abbassamento `.jx`, controllo Java e produzione del bytecode nel percorso di sviluppo, eliminando la doppia compilazione attuale. Il riuso del file manager è previsto dall’[API JavaCompiler](https://docs.oracle.com/en/java/javase/25/docs/api/java.compiler/javax/tools/JavaCompiler.html).

**Cache TeaVM corrette.** Usare le API pubbliche della versione fissata, con nuovo classloader applicativo e nuovo `TeaVMTool` per generazione dentro la JVM persistente. Conservare bytecode e timestamp invariati quando i contenuti non cambiano. Per classi modificate, verificare che il timestamp invalidi effettivamente la cache TeaVM; svuotare la cache posseduta quando tale condizione non è garantita, su cancellazioni, cambi di configurazione o compilazioni interrotte. Non riutilizzare classi applicative già caricate.

**Bundling e consegna.** Un processo Node mantiene i contesti esbuild; il vendor React cambia soltanto quando cambiano dipendenze o configurazione. Usare SSE per notificare subito le generazioni, con riconnessione e polling di recupero. Pubblicare atomicamente soltanto risultati completi. Conservare il caricamento tramite script rimovibile per evitare una voce ESM permanente per ogni aggiornamento. Il riuso dei contesti è supportato dall’[API esbuild](https://esbuild.github.io/api/#rebuild).

**Contratto di compatibilità.** Trasferire esclusivamente checkpoint tipizzati compatibili, mai oggetti Java o closure della generazione precedente. Conservare contatore, draft e focus; segnalare i reset incompatibili. Gli errori di compilazione lasciano utilizzabile l’app precedente.

Aggiungere `jx.devMode=auto|fast|maven`: `auto` usa il percorso veloce nelle configurazioni supportate, dichiarando eventuali fallback; `fast` fallisce esplicitamente se richiederebbe Maven per ogni modifica.

## 2. Esempio e generatore — ST-01–04

La home riproduce letteralmente il [template Vite + React v7.2.2](https://github.com/vitejs/vite/tree/v7.2.2/packages/create-vite/template-react): loghi, testi, colori, animazioni, collegamenti e contatore. Il comportamento è scritto in `App.jx`, con `@Component`, `static render()` e hook.

Conservare anche il testo originale che menziona `App.jsx`; il README spiega che il file effettivamente modificabile è `App.jx`. La demo Spring vive su `/api-demo`, senza alterare la home.

Un solo template canonico alimenta esempio e generatore. Il progetto generato contiene:

- `contract`: record e definizione dell’operazione, senza Spring o runtime browser.
- `web`: componenti Java/.jx, client generato e risorse.
- `server`: implementazione Spring e distribuzione della UI.

Introdurre il minimo contratto esercitato: `GreetingRequest`, `GreetingResponse`, interfaccia `GreetingApi` annotata con `@HttpApi` e `@Post("/api/greeting")`. Generare codec, client asincrono cancellabile, adapter Spring e impronta dello schema. Percorso HTTP e campi JSON hanno un’unica definizione. Il primo profilo supporta record con campi obbligatori String/boolean/int; forme ulteriori producono diagnostiche esplicite.

Il goal Maven `create`, utilizzabile senza POM, genera atomicamente il progetto, wrapper per Unix/Windows, versioni fissate e lockfile npm. Rifiuta destinazioni non vuote e percorsi che escono dalla destinazione. Non esegue codice durante la generazione.

## 3. Avvio completo ed editor — ST-05–06, HR-07–10

Il comando root `./mvnw jx:dev` possiede frontend, backend, readiness e arresto. Spring espone l’unica origine browser e inoltra le risorse di sviluppo al servizio frontend:

- Modifica UI: aggiornamento frontend, PID Spring invariato.
- Modifica backend: riavvio del solo backend.
- Modifica contratto: ricostruzione coordinata; client e server con schemi incompatibili rifiutano le operazioni, senza ritentare automaticamente mutazioni.

Riutilizzare il packaging web esistente e aggiungere starter Spring/BOM opzionali. Il JAR finale serve UI e API da una directory vuota, senza Node o Maven. La demo greeting è pubblica; non rappresenta un profilo autenticato.

IntelliJ, VS Code e TurboJ condividono lo stesso servizio. Prima file salvati, poi modalità esplicita di anteprima dei buffer non salvati. Endpoint editor autenticato su loopback, un proprietario delle modifiche per sessione, diagnostiche associate alla revisione e nessuna compilazione sul thread UI.

## Verifica e criteri di completamento

- CSS: zero invocazioni javac/TeaVM e nessun rimontaggio.
- Java/.jx: zero subprocessi Maven dopo il bootstrap nelle configurazioni qualificate.
- Confronto con build Maven pulito per errori, rinomina, cancellazione, costanti, generics e invalidazione delle cache.
- Almeno 100 aggiornamenti con stato compatibile conservato, risorse limitate e nessuna richiesta duplicata.
- Confronto visivo e funzionale con il template fissato, inclusi temi chiaro/scuro e movimento ridotto.
- Creazione fuori dal checkout, cache vuote, API Spring reale, errore/retry/cancellazione e arresto completo dei processi.
- Obiettivi da dimostrare: CSS p95 ≤200 ms; Java/.jx p95 ≤1 s sullo starter e ≤2 s su Todo/100 componenti. Un obiettivo mancato resta aperto.
- Onboarding previsto in tre comandi, con JDK 25, Maven iniziale e Node/npm installati. La promessa pubblica richiede artefatti realmente risolvibili; prima si qualifica un repository candidato isolato.
- Ogni modifica passa PR e Verify. Flag distinti per implementazione locale, qualificazione e pubblicazione; nessuna equivalenza tra test verdi e completamento generale della roadmap.
