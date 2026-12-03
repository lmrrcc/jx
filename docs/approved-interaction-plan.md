# R-27: qualificare almeno il 98% delle interazioni React

## 1. Obiettivo e criteri di accettazione

La base rimane **113 funzionalità e 6.328 coppie**. Il traguardo è **almeno 6.202 coppie qualificate**, contro le 157 attuali: occorrono **6.045 qualificazioni aggiuntive**, preservando quelle esistenti.

Una coppia dà credito soltanto quando un comportamento combinato osservabile è verificato mediante asserzioni esplicite su **React nativo e JX**, in tutte le modalità richieste dal suo contratto.

Regole vincolanti:

- Nessun credito per semplice compresenza, importazione di API, registrazione di marker o duplicazione dello stesso caso.
- Ogni coppia viene contata una volta, indipendentemente dal numero di scenari che la esercitano.
- Una funzionalità mancante o difettosa costituisce un gap da correggere; non giustifica una classificazione come “non applicabile”.
- Le coppie realmente non applicabili richiedono una motivazione individuale verificabile, rimangono nel denominatore e non danno credito.
- Se tali coppie rendono impossibile raggiungere 6.202, si prosegue comunque fino a qualificare tutte quelle applicabili, riportando il risultato effettivo e dichiarando il 98% non raggiunto.
- La chiusura richiede una verifica completa sul commit consegnato. Le tranche intermedie non completano questo incarico.

## 2. Inventario completo e conteggio verificabile

Versionare l’elenco delle 113 funzionalità della baseline e generare deterministicamente tutte le 6.328 coppie mediante automazione Java.

Per ogni coppia registrare:

- identificativo canonico e due funzionalità;
- famiglia di scenari;
- applicabilità e motivazione;
- contratto osservabile e controesempio che lo violerebbe;
- scenari e asserzioni associati;
- modalità obbligatorie.

Mantenere `tests/conformance/interactions.tsv` come registro delle prove eseguibili. Il nuovo inventario completo comprende anche le coppie ancora senza prove. Lo stato “qualificata” viene calcolato dagli esiti, mai inserito manualmente.

Rafforzare il reporter affinché:

- richieda tutti i testimoni obbligatori della coppia;
- invalidi il credito quando lo scenario fallisce dopo un’asserzione riuscita;
- rifiuti modalità obbligatorie saltate, marker sconosciuti e risultati incompleti;
- mantenga separati esclusioni di modalità e non applicabilità della coppia;
- mostri sempre qualificati, mancanti, falliti e non applicabili sul totale fisso di 6.328.

Eventuali funzionalità aggiunte successivamente avranno una matrice aggiuntiva: non potranno sostituire elementi della baseline o alterare questo obiettivo.

## 3. Campagna di implementazione e scenari

Prima censire tutte le coppie aperte, assegnando a ciascuna un contratto oppure una motivazione di non applicabilità. Poi implementare la campagna nell’ordine seguente, includendo gli incroci tra famiglie.

| Ordine | Famiglia | Comportamenti da verificare |
| --- | --- | --- |
| 1 | Stato, Context, store ed effetti | Aggiornamenti accodati, snapshot immutabili, dipendenze, callback correnti, trasferimento e chiusura delle sottoscrizioni, isolamento tra istanze. |
| 2 | Suspense e concorrenza | Transizioni, valori differiti, promesse, azioni e stato ottimistico; interattività durante l’attesa, completamenti fuori ordine, rifiuto, recupero e smontaggio. |
| 3 | Identità e composizione | Chiavi, liste, Children, Fragment, clonazione, props, componenti dinamici e generici; conservazione o reset corretto di stato, DOM, ref e ID. |
| 4 | DOM, eventi e form | Input controllati e non controllati, submit, focus, selezione, propagazione, payload, SVG, attributi, stile, escaping e HTML esplicito. |
| 5 | Classi e confini di rendering | Component/PureComponent, lifecycle, boundary, portal, Activity, lazy, Profiler e ViewTransition; proprietà, isolamento e cleanup attraverso i confini. |
| 6 | Rendering server e risorse | Streaming, prerender, resume, idratazione, metadata e risorse; isolamento tra richieste, cancellazione, backpressure, identità del DOM e politiche CSP. |
| 7 | Utility, diagnostica e alias | Contratti osservabili di act, batching, flushSync, diagnostica, versioni e lowering JSX. Nessun credito quando manca una reale relazione tra le due funzionalità. |

**Struttura dei consumer:**

- Componenti Java/`.jx` riutilizzabili per famiglia, con parametri tipizzati; evitare una classe distinta per ogni coppia.
- Implementazioni di riferimento indipendenti in React nativo.
- Generazione limitata a inventari, registrazioni e varianti di input già definite: non deve inventare automaticamente equivalenze o attribuire credito a tutte le combinazioni presenti.
- Struttura degli hook stabile per componente; nessuna selezione dinamica che ne cambi ordine o quantità durante gli aggiornamenti.
- Ogni interazione deve avere un’asserzione sul comportamento condiviso. Due verifiche indipendenti nello stesso scenario non bastano.
- Per i difetti scoperti: riproduzione sul consumer, correzione di compiler/bridge/runtime e controllo della regressione.

Non è prevista un’espansione delle API pubbliche. Le correzioni devono preservare i contratti esistenti e il percorso reale `.jx → Java → javac → TeaVM → React/React DOM`.

## 4. Verifica, mutazioni e capacità della CI

**Modalità di esecuzione**

- Interazioni browser: client, idratazione e lazy, salvo incompatibilità documentate.
- Contratti server: renderer Node reali; aggiungere un browser quando l’interazione comprende idratazione, eventi o applicazione delle politiche del documento.
- Confronti statici: utili per markup e serializzazione, senza attribuire credito a lifecycle o interattività.
- Operazioni concorrenti: barriere e completamenti controllati, senza attese temporali arbitrarie.
- Nessun aumento generalizzato dei timeout o retry automatico usato per nascondere instabilità.

**Efficacia delle prove**

Per ogni nuova famiglia e ogni difetto corretto aggiungere mutazioni pertinenti all’invariante verificata. Richiedere baseline riuscita, rilevazione tramite asserzioni dei casi associati e controllo dopo il ripristino. Errori di compilazione, timeout o guasti dell’infrastruttura non valgono come mutazioni rilevate.

**Esecuzione distribuita**

- Usare lo sharding e i report blob già supportati dal Playwright installato.
- Partire da otto shard di conformità, due worker per shard e massimo quattro shard contemporanei in CI.
- Compilare gli artefatti una volta per commit e verificarne la provenienza prima dell’utilizzo.
- Associare ogni risultato a commit, inventario, versioni degli strumenti e identificativo dello shard.
- Aggregare soltanto un insieme completo e coerente. Shard mancanti, duplicati, cancellati o appartenenti a commit diversi fanno fallire il controllo.
- Conservare il check obbligatorio `framework` come aggregatore finale di tutti i controlli.
- Allineare `tools/PrePush.java` e `.github/workflows/verify.yml` tramite un’unica definizione dei passi, preservando tutti i controlli esistenti. Localmente eseguire gli shard in sequenza per contenere l’uso delle risorse.

Aggiungere test del reporter e dell’aggregazione contro credito artificiale, risultati obsoleti, omissioni, duplicazioni, esclusioni improprie e fallimenti successivi a marker già emessi.

## 5. Consegna e limiti

Procedere con tranche verificabili:

1. Inventario completo, criteri di conteggio e analisi dell’applicabilità.
2. Reporter, aggregazione e CI distribuita, dimostrando che le 157 coppie esistenti mantengono il proprio esito.
3. Implementazione delle famiglie e dei relativi incroci, correggendo i difetti rilevati.
4. Checkpoint quantitativi a **1.582**, **3.164**, **4.746** e infine **6.202** coppie qualificate. Sono punti di controllo, non obiettivi sostitutivi.
5. Qualificazione conclusiva completa, elenco delle coppie residue e gate esplicito del 98%.

Ogni PR deve conservare le prove precedenti, riportare l’incremento effettivo e superare Verify. Utilizzare un solo ramo di lavoro per volta, eliminarlo dopo il merge e mantenere `main` come unico ramo permanente. Preservare la modifica locale dell’utente a `App.jx`.

La campagna mantiene la baseline attuale di browser e piattaforme. La qualificazione GA multipiattaforma, le cinque funzionalità differite e la conservazione avanzata dello stato delle classi restano lavori separati. Il raggiungimento del 98% certifica questa matrice di interazioni, non automaticamente tutta la parità React o la disponibilità GA.
