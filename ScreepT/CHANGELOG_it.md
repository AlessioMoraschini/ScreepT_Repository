## 0.9.137 - 2027-01-02

> Non si perde più nulla, seconda parte: testi non salvati, chat, note e aggiornamenti

### Improved
- **Dopo un blocco o una chiusura forzata le schede tornano**: anche quelle dei file salvati, con la stessa in primo piano.
- **Aggiornamento:** se si interrompe (corrente, PC spento) ScreepT torna alla versione vecchia o completa quella nuova. Nell'ultimo istante del cambio può ancora fermarsi e darti il link per riscaricarlo: i tuoi dati restano.
- Salvare sopra un file esistente ora chiede conferma anche per PDF, log, note e registrazioni, e ScreepT avvisa se un file è stato cambiato da un altro programma.
- Apertura, salvataggio, formattazione e sostituzione più veloci sui file grandi; meno memoria occupata da schede, log e finestre chiuse.

### Fixed
- **I testi mai salvati** di una scheda nuova potevano essere cancellati all'avvio successivo, senza domande, se nel frattempo si apriva un'altra copia di ScreepT, se era in uso un altro file di impostazioni o se le impostazioni non si potevano scrivere.
- **Chat sicura:** i messaggi arrivati mentre chiudevi la chat potevano andare persi, anche se l'altra persona li vedeva consegnati; oltre 200 messaggi in attesa non venivano tenuti tutti; riaprendo la chat i messaggi potevano essere fuori ordine.
- **Chat sicura, privacy:** la foto del profilo poteva contenere il luogo dello scatto. Viene ripulita anche quella già scelta.
- **Pannello shell:** premendo di nuovo Esegui senza cliccare nel testo, il comando poteva partire senza l'ultima lettera. Le risposte a un programma che chiede qualcosa ora gli arrivano, una volta sola.
- **Immagini chiave:** rigenerarne una con "sovrascrivi" cancellava la vecchia prima che la nuova fosse pronta.
- **Sicurezza degli aggiornamenti:** un file che non si riusciva a leggere superava il controllo dell'impronta, e all'avvio si potevano caricare altri file di programma rimasti nella cartella. Ora si usano solo quelli verificati.
- **Impostazioni:** ScreepT non partiva con il file delle impostazioni mancante o rovinato, o dopo aver importato quelle di un'altra versione. Due copie aperte non si cancellano più a vicenda voci del vault e note.
- **Formatta** poteva cambiare il testo in alcuni linguaggi (stringhe su più righe, yml, SQL, JSP...). Nel dubbio ora lo lascia com'è.
- **Base64** perdeva emoji e accenti; cifrare o decodificare un testo toglieva gli spazi all'inizio e alla fine.
- **LogSearch:** `"-Xmx"` tra virgolette nascondeva le righe invece di trovarle; alcune espressioni con parentesi quadre perdevano righe.
- **Albero dei file:** Elimina dal menu del tasto destro poteva agire sul file selezionato prima.
- **Note rapide, Markdown, macro, calcolatrice:** vari casi in cui si perdeva un testo o il risultato era sbagliato.
- **Immagini:** la conversione in blocco e la pulizia dei metadati potevano sostituire altri originali; TIFF a più pagine e PSD trasparenti.
- "Genera casuale" a partire da una parola spesso non faceva nulla. Con tastiere straniere AltGr e una lettera potevano aprire uno strumento mentre scrivevi.
- La fine di un file scritto su una sola riga lunghissima non blocca più l'editor. Aprirne uno da 1 MB è ancora lento.

## 0.9.136 - 2027-01-01

> Chat sicura: risposte, reazioni, foto preparate, e non serve essere online insieme

### New
- **Chat sicura: rispondi a un messaggio e reagisci con un'emoji.** Clic destro su un messaggio. Funzionano anche con l'app Android; le versioni vecchie le vedono come testo.
- **Chat sicura: foto e video si preparano prima di partire**: più piccoli se vuoi, e senza luogo, data e fotocamera scritti dentro.
- **Chat sicura: file e inviti aspettano chi non è online** e partono da soli, anche dopo aver chiuso ScreepT. Un file o un messaggio in attesa si può fermare.
- **Da amministratore (Windows) si possono trascinare i file da Esplora risorse**, e le ricerche per nome e nel contenuto e il filtro dell'albero sono più veloci sui dischi NTFS grandi.
- Il titolo e uno scudo in alto a destra mostrano con quali permessi gira ScreepT.

### Improved
- Code Comparator funziona con Java 17 e successivi.
- Chat sicura: molti messaggi insieme non bloccano più la finestra, e i file di una chat salvata si leggono solo quando servono: meno memoria.
- Chat sicura: i vecchi indirizzi di chi cambia spesso rete non si accumulano più, quindi ci si collega prima.

### Fixed
- **Chat sicura, privacy:** le foto HEIC, WebP, AVIF, TIFF e RAW potevano partire con il luogo dello scatto. Ora vengono pulite, oppure ScreepT dice che non può farlo. La pulizia torna sempre attiva per i file successivi.
- **Chat sicura:** un file andava perso se chiudevi la chat mentre partiva; i file arrivavano in un altro ordine; un link lungo rendeva illeggibile tutto il messaggio; un messaggio in attesa partiva anche dopo averlo eliminato.
- **Chat sicura:** "Elimina per tutti" poteva togliere un altro messaggio con le stesse parole; una reazione poteva spostarsi su un altro messaggio; una risposta perdeva la citazione se guardavi un'altra chat.
- **Chat sicura:** una chat salvata che si è rovinata viene riparata, senza perdere ciò che arriva dopo.
- **Riavvia e poi Annulla** sui file non salvati riavviava lo stesso. Se rispondi No ai permessi di amministratore, ScreepT torna com'era.
- **I testi recuperati dopo un blocco** non coprono più un file cambiato nel frattempo: si aprono in una scheda a parte.
- Image Studio: un JPEG rovinato poteva risultare pulito pur avendo ancora i metadati.
- LogSearch: avvisa quando un log UTF-16 si vede solo in parte perché il disco è pieno, e cancella le copie temporanee rimaste dopo un blocco.

## 0.9.135 - 2026-12-31

> Non si perde più nulla: testi non salvati, chat, nomi e accenti

### New
- **Editor di file: i testi non salvati tornano dopo un blocco.** Ogni 30 secondi vengono copiati a parte, nella cartella dati di ScreepT del tuo utente (in chiaro, mai le schede cifrate); una chiusura normale cancella le copie. Segue l'opzione Salva automaticamente i file temporanei.
- **LogSearch legge i log UTF-16** (PowerShell, SQL Server...), anche mentre crescono. Anche Cerca testo nei file trova i testi nei file UTF-16.
- Il doppio clic su un PDF lo apre nel suo visore, se il visore PDF e Tesseract sono installati.
- CreepT: le proprietà principali del formato dei file hanno ora una dimostrazione verificata al computer in Lean 4 (il progetto, non il codice). Vedi il paper nella guida.

### Improved
- **Chat sicura: le chat nuove si salvano su questo PC fin da subito**, cifrate, e ciò che ricevi viene scritto all'istante. Se una chat non salvata sta per perdere messaggi, ScreepT lo chiede prima di chiudere.
- Molti più testi tradotti in tutte le lingue ed errori più chiari: quando manca internet, la chat e i plugin lo dicono.
- Testi difficili o impossibili da leggere col tema chiaro, caratteri cinesi e giapponesi mostrati come quadratini, nomi tagliati con lo zoom al 125% o più.
- Le domande pericolose (file cancellati per sempre, immagini chiave) hanno No come risposta pronta.

### Fixed
- **Salva con nome** cambiava il nome scritto (`app.properties` diventava `app.txt`) e l'editor aggiungeva un a capo finale che non c'era.
- **Editor di file:** scrittura lentissima con la mappa aperta; finestra che non compariva se un file dell'ultima sessione non si leggeva; nomi con la virgola persi dai file recenti; lo stesso file riaperto in due schede.
- **CreepT:** "Interrompi" non fermava le modalità moderne; su Linux e Mac dalla seconda volta non succedeva nulla; l'importazione di un workspace cifrato non funzionava.
- **Con una lingua diversa dall'inglese, i dati potevano apparire tradotti:** celle di un foglio, nomi di file, risultati dei comandi.
- **Calcolatrice:** risultati sbagliati in catene come 8-3-2, nelle equazioni e nella differenza tra due date.
- **Image Studio:** errori di memoria con le foto del telefono, un filtro sempre nero.
- **Carica configurazione** accettava qualunque file e azzerava tutte le opzioni.
- **Console:** accenti rovinati nei nomi e negli errori; Ferma lasciava vivo il programma.
- LogSearch: mentre scrivevi, ogni lettera saltava al risultato successivo.
- Chat sicura: il nome dell'account Windows veniva proposto, e mandato ai gruppi, come tuo nome.
- Markdown Viewer e Code Comparator (aggiorna i plugin): salvare un file con la vecchia codifica di Windows ne rovinava gli accenti.

## 0.9.134 - 2026-12-30

> Una casa nuova per la chat, note insieme, Google Drive ritrovato

### New
- **Note rapide, workspace dentro ai workspace.** Fino a quattro livelli, come cartelle, da scegliere in un albero, con preferiti e ultimi usati in cima.
- **Note rapide, workspace condivisi.** Più persone scrivono nelle stesse note attraverso una cartella che vedono tutte (Google Drive, OneDrive, Dropbox, un disco di rete), senza dare account a ScreepT. Funziona anche senza connessione e unisce tutto dopo; se due persone cambiano la stessa nota restano entrambi i testi. In quella cartella le note sono testo semplice: chi la vede può leggerle.
- Editor di file: workspace preferiti, in cima al menu dei workspace.
- Chat sicura: backup e ripristino di chiavi, contatti, gruppi e chat salvate in un solo file cifrato, lo stesso su PC e Android.
- Chat sicura: conferme di lettura, che si possono spegnere.
- Chat sicura: quanto traffico del giorno è usato sul server, nelle impostazioni e prima di inviare un file. Informativa privacy a un clic.

### Improved
- **Chat sicura, server nuovo e molto più veloce:** `https://chat.am-design-development.com/v1`, aperto a tutti, con [codice open source](https://github.com/AlessioMoraschini/scpt-link-relay). Chi aveva il server di ScreepT ci passa da solo, ogni altro indirizzo resta. **Tu e i tuoi contatti dovete usare lo stesso server: devono aggiornare anche loro** (0.6.7 o successiva su Android).
- Chat sicura: elimina per tutti funziona anche con file e gruppi. Una chiave nuova chiede una password di almeno 16 caratteri e mostra quanto è robusta.
- I ringraziamenti citano Agostino Buttarelli, amico e primo vero tester di ScreepT.

### Fixed
- **Google Drive e altri dischi che arrivano tardi.** Se il disco non è pronto quando parte ScreepT, workspace, recenti e file aperti non si perdono più: si aprono da soli quando arriva, anche se è cambiata la lettera o il percorso di una cartella condivisa.
- Chat sicura: un file inviato proprio mentre l'altro lato restituiva la linea poteva perdersi.
- Editor di file: l'incolla rettangolare funziona di nuovo con Java 9 e successivi.

## 0.9.133 - 2026-12-29

> Posto per molte più persone sullo stesso server

### Improved
- **Chat sicura, linee solo quando servono.** Una chat che passa dal server prende una linea solo mentre scrivi, mandi un file o un gruppo ha novità, e la restituisce dopo circa tre minuti di silenzio. Prima ogni coppia di contatti con ScreepT aperto ne teneva una, anche senza dirsi niente. Continui a vedere chi c'è, il primo messaggio dopo un silenzio può metterci un secondo o due in più, e un file aspetta la linea da solo.
- **Gruppi.** Le novità arrivano anche ai membri che in quel momento non hanno una linea, pure tramite un amico in comune.
- **Elimina per tutti** funziona anche senza una linea.
- Funziona con le versioni precedenti: la linea si libera solo tra due dispositivi che hanno entrambi questa (0.6.4 su Android).

## 0.9.132 - 2026-12-28

> Sempre in contatto

### New
- Chat sicura: scrivi anche a chi non c'è. Se la chat può usare il server, i messaggi aspettano lì, sigillati (non può leggerli), e il contatto li trova un attimo dopo aver aperto ScreepT, anche se nel frattempo il tuo PC è spento. Vengono cancellati dal server appena arrivano, al massimo dopo 30 giorni. Servono a entrambi questa versione (0.6.2 su Android), il server permesso per quella chat, e di essere stati online insieme una volta dopo l'aggiornamento. File e gruppi richiedono ancora che siate online tutti e due, o il relay del gruppo.

### Improved
- Editor di file: il font predefinito torna Consolas. Chi era passato a quello nuovo con la 0.9.131 lo ritrova; ogni altro font resta.
- Chat sicura: ogni messaggio dice dov'è (non ancora inviato, sul server, arrivato), e una chat con messaggi in attesa spiega perché e cosa fare, con un pulsante.
- Il relay avviato da ScreepT spiega nella sua finestra cos'è, come si usa e chi può usarlo, e mostra quante chat ci passano. Ha anche limiti per ogni indirizzo: una persona sola non può riempirlo.
- Chat sicura: non serve più riconnettere a mano. Quando apri la chat, scegli un contatto o il PC si risveglia, le linee che sembrano vive ma non lo sono vengono trovate e rifatte in pochi secondi, anche se l'altro ha cambiato rete o indirizzo. Se non tocchi nulla se ne accorge da sola in circa mezzo minuto (serve questa versione a entrambi, e il server 0.1.4).
- Chat sicura: se il server fa entrare solo chi ha il codice di accesso (è ancora in sviluppo) ScreepT te lo dice, con il punto in cui scrivere il codice e cosa fare senza. Se il server è occupato la chat aspetta, invece di cadere.
- Chat sicura: il relay avviato su questo PC mostra gli indirizzi da mandare, per la stessa rete e da fuori, ognuno con il suo pulsante Copia. Con UPnP attivo chiede anche al router di aprire la porta.
- Nella home c'è anche il pulsante della chat sicura.

### Fixed
- Chat sicura: due contatti con la linea caduta nel momento sbagliato potevano cercarsi sul server senza incontrarsi mai.

## 0.9.131 - 2026-12-28

> Tutto a colpo d'occhio

### New
- Chat sicura: chat e inviti nuovi funzionano anche fuori casa, dati mobili compresi. Prima vi collegate direttamente; se non riesce la chat passa da sola dal SCPT Link Server, che non vede mai quello che scrivete. Per non usarlo mai basta togliere una spunta in Impostazioni > Server. Le chat che avevi già restano come le hai impostate. E chi ha un nome utente sullo stesso server si può invitare per nome, senza copiare nulla. I nomi utente tengono le maiuscole.
- Chat sicura, Impostazioni > Connessione: un pulsante avvia un relay su questo PC, in una finestra sua. Resta acceso finché non la chiudi, anche senza ScreepT, e non ce n'è mai più di uno.
- Chat sicura: quando una connessione non riesce dice perché (chat chiusa, reti diverse, nessuno risponde, invito non più valido, contatto non riconosciuto) e cosa fare. Avvisa anche quando un dispositivo della tua rete continua a chiamare senza essere tra i contatti.
- Chat sicura: Impostazioni > Connessione mostra se il firewall di questo PC lascia entrare la chat e lo apre (o toglie le regole) con un pulsante, su Windows e Linux (ufw, firewalld). Non cambia nulla se non lo chiedi tu.
- Editor di file, pannello Struttura (Alt+O): classi, funzioni e titoli del file sempre accanto al testo, con un filtro; segue il cursore. C'è anche per JSON, XML e HTML.
- JSON e XML: il primo errore è sottolineato mentre scrivi, con riga, colonna e motivo. Nel menu Testo: controlla, formatta e compatta in una riga.
- ScreepT ti guida dal primo minuto: un benvenuto con le sue funzioni migliori, poi una piccola scheda la prima volta che apri ogni sezione o strumento. Con le frecce le scorri tutte, dalla più utile. Si disattiva dalla scheda o nelle Opzioni generali.
- Aiuto, Insegnami qualcosa di nuovo su ScreepT: tutte le funzioni che vale la pena conoscere in ordine di importanza, con precedente e successivo, pronte da provare.
- Nuovo tema ScreepT Neon, cyberpunk ma riposante: nelle preferenze dell'interfaccia, con il suo tema per l'editor (screept-neon).

### Improved
- Meno memoria mentre lavori: dopo un file grande o una ricerca lunga, ScreepT restituisce la memoria al sistema quando fai una pausa o lo minimizzi.
- Menu Aiuto in ordine: guida, licenza e novità insieme, poi gli aggiornamenti, e i log in un menu loro. Pagina iniziale, riavvio e uscita ora sono in File.
- Vai al simbolo: riconosce meglio TypeScript e non elenca più un "if" come funzione.
- Aprire un file dal menu del tasto destro di Windows è più veloce, e col launcher nascosto c'è una sola finestra di caricamento invece di due.
- Editor di file: nuovo font predefinito, un po' più pieno e morbido (Source Code Pro se il PC lo ha), grande come il testo del Terminale di Windows. Chi usava il vecchio predefinito passa a questo una volta sola; ogni altro font resta.
- Editor di file: lo zoom tiene fermo il testo sotto il mouse; col mouse altrove, la riga del cursore.
- Icone più piccole a destra nella barra dei menu.
- Più file aperti insieme da Windows con ScreepT chiuso finiscono in una sola finestra.

### Fixed
- Windows: anche i file con un % nel nome si aprono dal menu del tasto destro.
- Vai al simbolo: i nomi del file non vengono più tradotti.
- Editor di file: una scheda chiusa libera la sua memoria; prima il suo testo restava in memoria fino all'uscita.
- Editor di file: i numeri di riga non cambiano più grandezza dopo uno zoom.
- Visore di Word, Excel e OpenDocument: leggibile anche con i temi scuri, e i colori seguono il tema quando lo cambi.
- Primo avvio: il benvenuto poteva non comparire.
- ScreepT Light: il pulsante principale delle finestre aveva il testo bianco su bianco.
- Aggiornamenti: le licenze delle librerie non più usate vengono tolte, così l'elenco corrisponde alla versione installata.

## 0.9.130 - 2026-12-28

> Segnalibri e modifiche a portata di mano

### New
- Editor di file, segnalibri: Ctrl+Shift+F2 li rimuove tutti, il clic destro nel margine apre l'elenco con l'anteprima di ogni riga, e fermando il mouse su una bandierina vedi posizione e tasti.
- Editor di file: F7 e Shift+F7 vanno alla modifica successiva e precedente dall'ultimo salvataggio. Tutti questi tasti si possono cambiare in Testo, Scorciatoie da tastiera.
- Mappa del documento: mostra le righe cambiate con gli stessi colori dell'editor, aggiornate mentre scrivi, e i segnalibri. La striscia accanto riassume tutto il file: cliccala per saltare al punto.

### Fixed
- I segnalibri restano sulle loro righe quando un file viene riletto dal disco; prima finivano tutti sulla prima riga.
- Linux: cartelle, file e pagine web si aprono anche sui desktop senza integrazione con Java, il pannello di rete trova il gateway senza netstat, il pulsante della cartella di avvio automatico apre quella giusta, e il riavvio come amministratore, solo per Windows, non può più lasciare ScreepT chiuso a metà.

## 0.9.129 - 2026-12-28

> Voce e dettatura, tutto sul tuo PC, e parole più chiare su ciò che è ancora beta

### New
- Dettatura: parli e ScreepT scrive, con la punteggiatura, nel file editor, nelle note rapide e nella chat sicura (Ctrl+Alt+Maiusc+Spazio).
- Lettura ad alta voce con voci naturali in sette lingue, 17 tra cui scegliere: la frase è evidenziata, con pausa, salto, velocità e volume in una barra sotto il testo.
- Voci e modelli si scaricano solo se lo chiedi, poi funzionano senza internet: nessun testo e nessuna registrazione esce dal PC. Serve la versione 2 del plugin TextToSpeech.
- Personalizza UI e Strumenti, Voce e dettatura: voce, altoparlanti, microfono, volumi, prove e opzioni avanzate.
- Studio vocale (Plugin, Speech Plugin): trasforma un testo in un file audio, scegliendo voce, velocità e formato, o registrazioni e video in testo o sottotitoli (.srt), anche molti file di fila. Mostra sempre a che punto è e quanto manca, e ciò che è già scritto non va perso.

### Improved
- Menu Preferenze: le impostazioni del launcher hanno un'icona tutta loro.
- Barra del file editor: il pulsante Base64 è grande come gli altri e apre un menu per codificare o decodificare.
- Pannello clipboard: il testo usa il carattere e la dimensione dell'interfaccia, invece di uno suo più grande.
- Meno memoria: circa 80 MB in meno a riposo, e molta meno dopo aver aperto e chiuso tanti file. Le schede chiuse, la mappa dell'editor e la ricerca dei file per nome ora restituiscono tutto ciò che usavano.
- Avvio più veloce, soprattutto quando ScreepT si apre nel file editor.
- Nuova memoria iniziale predefinita, 48 MB invece di 128: cresce solo quando serve. Un valore scelto da te non viene toccato.
- Crypter e chat sicura dicono più chiaramente, prima dell'uso e nella licenza, che sono in beta, non verificati da esperti indipendenti e senza garanzia; il codice è aperto su GitHub.
- L'icona di Creepter nel menu si vede bene anche sui temi scuri.
- Launcher: i pulsanti ora sono in righe uguali e simmetriche, e le impostazioni di rete e proxy hanno un pulsante col loro nome.
- Launcher: i pulsanti dell'icona sul desktop e del menu Start dicono cosa fanno. Creano o rimuovono il collegamento e, se è di un'altra copia di ScreepT, lo passano a questa, così non ce n'è mai più di uno (Windows).
- Opzioni generiche e Personalizza UI e Strumenti hanno a sinistra l'albero delle sezioni; la ricerca filtra albero e pagina mentre scrivi.
- "Personalizza grafica" ora si chiama "Personalizza UI e Strumenti", nel menu e nella finestra: contiene anche le opzioni dell'editor e della voce. Le tue impostazioni non cambiano.
- Dettatura: i rumori come (keyboard clicking) non vengono più scritti, a meno di chiederlo nelle opzioni. La velocità di lettura delle opzioni è quella da cui parte ogni lettura.
- Dettatura: di' "a capo" o "newline" per andare a capo; le parole si cambiano nelle opzioni, per ogni lingua. Le icone di altoparlante e microfono sono rosse mentre sono in funzione.

### Fixed
- Un plugin installato o aggiornato con il launcher nascosto spariva dopo il riavvio: ora l'applicazione parte sempre con i plugin davvero installati.
- I file aperti e chiusi nell'editor restavano in memoria fino alla chiusura di ScreepT, e ognuno lasciava un thread di sistema e la sua cartella in uso.
- Cerca file per nome: chiudere la finestra ora ferma la lettura della cartella.

## 0.9.128 - 2026-12-27

> Icone nuove, suoni nuovi e un correttore italiano migliore, link e nomi più sicuri, e nessuna scheda non salvata si perde più in silenzio

### New
- Icone ridisegnate in tutta l'app, dalla raccolta libera Tabler.
- Puppynoid ha grafica, musiche e suoni nuovi; Snake e la calcolatrice hanno immagini nuove, l'app suoni nuovi.

### Improved
- Home: i pulsanti sono in alto e sempre presenti. L'assistente si apre in basso, cresce fino ai pulsanti e poi scorre (rotella, PagSu, PagGiù).
- Correttore italiano: dizionario molto più ricco, e le parole con l'apostrofo (l'amico, dell'acqua) sono riconosciute.
- I link nei documenti aprono solo pagine, mail e documenti, mai programmi o cartelle di rete.
- I nomi ricevuti nella chat sicura vengono ripuliti prima di essere mostrati; il relay ha limiti di memoria e abbina bene le riconnessioni.
- Aggiornamenti e riavvio usano il Java con cui gira ScreepT: non serve averne uno installato sul PC.
- Guida completa in italiano; elenco completo delle librerie e delle loro licenze.

### Fixed
- Chiudendo ScreepT, una scheda nuova mai salvata poteva andare persa senza chiedere.
- Calcolatrice: con il tema scuro i messaggi di errore non si leggevano; anche i testi sono più chiari.
- Puppynoid: la finestra era disegnata tagliata, e l'audio poteva sembrare acceso mentre era spento.
- La password del proxy viene data solo al proxy.
- XML: la formattazione conserva testo misto e spazi, e un file non può più leggerne altri.
- Percorsi con doppi spazi, e script, link e terminale su Linux e macOS.
- Linguaggi personali: C++ e C# non condividono più lo stesso file.

## 0.9.127 - 2026-12-26

> Finestre molto più veloci ad aprirsi, un tema chiaro accanto a quello scuro, e diversi modi di perdere una nota o prendere i file sbagliati non ci sono più

### New
- **ScreepT Light**: il gemello chiaro di ScreepT Dark, in Preferenze > Personalizza grafica > Stile dell'interfaccia. Il predefinito non cambia.
- Chat sicura: chi invita sceglie quanto dura l'invito, da 10 minuti a 24 ore.

### Improved
- Le finestre si aprono molto più in fretta la prima volta: editor, Creept, preferenze, Image Studio, spazio su disco. Ridotto a icona, ScreepT non usa quasi processore.
- Cerca nei file: finestra più chiara (cosa, dove, opzioni). La ricerca per nome risponde mentre la cartella viene ancora letta, e dice quando non trova niente.
- "Salva con nome" prosegue sul nuovo file: i salvataggi successivi vanno lì e il primo file resta com'era. Un file aperto in un'altra scheda non viene sovrascritto.
- Elimina per estensione ignora maiuscole e minuscole: jpg vale anche per JPG.
- Convertitore multimediale e barra in basso dell'editor più leggibili; tradotti i titoli delle finestre e molti testi rimasti in inglese.

### Fixed
- Note rapide: una nota con certi caratteri incollati dal web spariva al riavvio; un file delle note illeggibile viene messo da parte invece di essere sovrascritto.
- Appunti: un testo che non si riusciva a salvare andava perso cambiando file.
- Cerca nei file: i filtri potevano includere o saltare i file sbagliati (il punto valeva qualsiasi carattere, le esclusioni dopo virgola e spazio erano ignorate).
- Esportazione di un workspace: con un workspace che non esiste più veniva esportato quello scelto prima.
- File zip: un file illeggibile veniva saltato senza dirlo.
- Chat sicura: anche chi invita tramite un relay lo ricorda, così i due si ritrovano quando cade la linea.

## 0.9.126 - 2026-12-26

> Più veloce ad avviarsi e più facile dal primo minuto: la home avvia quello che ti serve, menu e opzioni parlano chiaro e le password sbagliate vengono spiegate

### New
- Home: sei pulsanti per scrivere, aprire un file, cercare nei file, criptare, aprire le tue password e leggere la guida.
- Menu File: nuovo file, apri, salva e salva con nome (Ctrl+O funziona da ogni pagina). Le voci di configurazione sono in Preferenze > Configurazione (avanzata).
- Vault password: se non ne hai ancora uno, la finestra spiega cos'è e come crearlo.

### Improved
- ScreepT e il suo launcher si avviano molto più in fretta: sul nostro PC di prova la finestra è pronta in circa metà tempo.
- Launcher: le opzioni di avvio mostrano solo quelle che contano, le altre sono in "Opzioni avanzate"; la finestra dei requisiti dice chiaramente se manca qualcosa.
- Creept: prima di decriptare scegli tra una cartella e "solo finché ScreepT è aperto"; se non riesce, il messaggio dice perché (ad esempio password sbagliata) e non restano cartelle vuote.
- Creept: le frasi lunghe sono accettate come buone password; "Password1234" non sembra più robusta.
- Opzioni: nomi più chiari (Applica, Controllo delle password, Avvisami degli errori).
- Editor di testo: i file nuovi partono come testo semplice; il campo password vuoto non è più rosso.

### Fixed
- Le modifiche ai file decriptati "solo finché ScreepT è aperto" andavano perse alla chiusura senza avviso.
- Editor di testo: la password si leggeva a schermo quando si arrivava al campo con la tastiera.
- I messaggi su più righe perdevano gli a capo.
- La velocità della lettura vocale tornava a 100 a ogni avvio.
- Plugin: un download poteva fallire con il PC molto occupato.
- Launcher: una conferma poteva aprirsi dietro la sua finestra; "Reset" non ripristinava il garbage collector.
- Aprire un file poteva rimettere, nel file di configurazione, le opzioni com'erano all'avvio di ScreepT.
- Editor di testo: un file che non si può leggere (ad esempio bloccato da un altro programma) viene segnalato, invece di aprirsi come scheda vuota.
- Incollare file nell'albero chiede prima di sostituire quelli già presenti; una copia incompleta viene segnalata.
- Image Studio: salvare un'immagine più piccola sopra una più grande lasciava resti della vecchia; alla chiusura viene chiesto delle immagini non salvate.
- Aprire un file con ScreepT già aperto porta davanti la sua finestra, e dopo un crash ScreepT si riapre normalmente.
- Launcher: si aprono i file con accenti o % nel nome; il Java scelto a mano e il proxy vengono ricordati.
- Aggiornamenti: se un file è in uso puoi riprovare, invece di ottenere un aggiornamento incompleto.

## 0.9.125 - 2026-12-26

> File più al sicuro: salvare, rinominare ed eliminare non può più far perdere dati, e OneDrive non provoca più false domande "file modificato"

### Improved
- Vault password: rifatta la finestra aperta dai pulsanti gialli Vault: campi chiari, avanzamento durante lo sblocco, titolo e utente di ogni voce, ricerca con frecce e Invio.
- Editor di testo: se salvi caratteri che la codifica del file non può contenere, ora chiede se usare UTF-8 invece di scrivere "?".
- Testi secondari più leggibili in tutte le finestre, con tema scuro e chiaro; i testi tagliati in alcune finestre (pulizia metadati, proprietà file, schemi di colore) ora si vedono per intero.
- Eliminando file dall’albero viene detto quali non è stato possibile eliminare.

### Fixed
- Editor di testo: con OneDrive e programmi simili la domanda "file modificato, ricaricare?" tornava anche se il contenuto non era cambiato.
- Editor di testo: un salvataggio fallito (per esempio a disco pieno) poteva far perdere il file e risultare riuscito. Ora il vecchio contenuto resta finché il nuovo non è scritto per intero.
- Rinominare un file cambiando solo maiuscole e minuscole poteva eliminarlo su Windows.
- Elimina per estensione: una voce vuota nell’elenco eliminava tutti i file; annullare dava errore.
- L’eliminazione di una cartella non segue più collegamenti e giunzioni verso altre cartelle.
- Editor di testo: applicare le opzioni spegneva il correttore ortografico, e le parole aggiunte al dizionario si perdevano a ogni uscita.
- Chiudere l’applicazione dopo un "salva tutto" fallito non fa più perdere in silenzio il testo non salvato.
- Dopo alcuni errori l’applicazione smetteva di mostrare i successivi.

## 0.9.124 - 2026-12-24

> Chat sicura rifatta: una sola finestra semplice per persone e gruppi, chat eliminabili, messaggi non letti conservati e chat che sopravvivono al cambio di indirizzo

### New
- Chat sicura: clic destro su una chat per eliminarla, con tutto ciò che ha su questo PC; per un gruppo significa uscirne. Una conferma dice che cosa si perde.
- Chat sicura: i messaggi non letti sono in grassetto con un numero nell’elenco, anche dopo aver chiuso e riaperto la chat; la finestra mostra l’ultimo accesso di una persona.
- Chat sicura: a ogni accesso un avviso dice dove sono i dati su questo PC e avverte che la stessa cartella contiene anche la tua chiave privata. "Cosa contiene?" spiega file per file cosa non va mai eliminato.
- Chat sicura: dalle impostazioni puoi esportare una copia della tua chiave privata, dopo un avviso che spiega come tenerla al sicuro. La copia resta protetta dalla sua password.
- Chat sicura: fino a 6 persone o gruppi possono restare in cima all’elenco, con una stellina. Clic destro su una chat > Aggiungi ai preferiti.
- Chat sicura: gli avvisi su chi non è raggiungibile dicono quando non c’è niente da fare e quando serve un nuovo invito, con i nomi e anche per i gruppi. Con un server o un relay non chiedono mai un invito.
- Chat sicura: la guida è anche in italiano, e i messaggi che comparivano in inglese ora seguono la lingua dell’applicazione, anche se la cambi con la chat aperta.
- Chat sicura: quando l’indirizzo di questo PC cambia vieni avvisato e i contatti imparano da soli quello nuovo. Un nuovo invito a chi già conosci continua la stessa chat, riconosciuta dalla sua chiave.

### Improved
- Chat sicura: persone e gruppi in una sola finestra e in un solo elenco, con pulsanti chiari; un unico punto accetta ogni tipo di invito e le finestre si aprono grandi quanto serve. Ciò che serve a pochi è sotto Opzioni avanzate.
- Chat sicura: le richieste di ingresso e i voti dei gruppi restano visibili in alto finché non rispondi; un gruppo dice sempre che cosa sta aspettando.
- Chat sicura: un messaggio perso con una connessione interrotta viene rimandato, mai due volte.
- Chat sicura: la guida è riscritta, breve e passo per passo, con cosa fare quando qualcosa non funziona.
- La guida aperta da una finestra ha il pulsante Ingrandisci (F11) ed è più grande; le immagini della chat sicura sono più grandi e nitide.

### Fixed
- Chat di gruppo: le richieste di ingresso e di lettura dei messaggi precedenti non arrivavano sempre agli altri, e tramite relay i voti non si sommavano.
- Chat di gruppo: chi usciva e rientrava poteva restare senza leggere né i messaggi vecchi né i nuovi.
- Editor di testo: aprendo un risultato della ricerca nel contenuto dei file, la riga trovata poteva restare sospesa sopra le schede e il resto della finestra.
- Editor di testo: con una stringa molto lunga su una riga, come in molti file JSON, una selezione o un risultato di ricerca poteva disegnare il testo sopra l’albero dei file.

## 0.9.123 - 2026-12-21

> Novità: l’unione PDF può scrivere il nome del file su ogni pagina e prendere intere cartelle; guide animate per la chat sicura

### New
- Editor PDF, Unisci: può scrivere il nome del file di origine su ogni pagina del risultato, in alto o in basso e a sinistra, al centro o a destra (icone come in Word nella finestra di unione).
- Editor PDF, Unisci: Aggiungi... accetta anche le cartelle e prende tutti i PDF trovati, con l’opzione per includere le sottocartelle. Un PDF già in elenco non viene mai aggiunto due volte.

### Improved
- Chat sicura: la guida si apre da sola la prima volta che apri la chat e la sua sezione inizia ora con quattro guide animate fatte con schermate vere (contatto singolo, gruppo, relay, SCPT Link Server).
- Il visualizzatore della guida ora riproduce le immagini GIF animate.

## 0.9.122 - 2026-12-21

> Corretto: blocco all’avvio su Linux e macOS quando c’era un aggiornamento disponibile

### Fixed
- L’avvio non si ferma più sul loader (98-99%) su Linux e macOS quando c’è un aggiornamento di ScreepT o di un plugin, o il server degli aggiornamenti non è raggiungibile: il controllo all’avvio non blocca più il thread della finestra.

## 0.9.121 - 2026-12-20

> Novità: SCPT Link Server opzionale per la chat (lo scegli per ogni chat), una sezione privacy e messaggi che aspettano i contatti offline

### New
- Chat sicura, SCPT Link Server (opzionale): per ogni chat scegli tra “Solo diretto (peer to peer)”, il predefinito, e “Anche tramite il SCPT Link Server”. La scelta ha una spiegazione chiara di cosa comporta (quando funziona, cosa vede il server, per quanto restano i dati) e un’icona di avviso quando il server è attivo. Il server di questo sito è già inserito nelle impostazioni; non gli viene inviato nulla finché una chat non lo usa. Il server instrada messaggi cifrati e non li legge mai; il tuo indirizzo di rete è salvato solo sigillato, leggibile solo da chi autorizzi, e dimenticato dopo circa 10 minuti.
- Chat sicura: un nome utente opzionale (3-24 caratteri, chi arriva prima lo prende) permette ai contatti autorizzati di trovarti tramite il server. Il nome viene verificato col server appena salvi le impostazioni.
- Chat sicura: un messaggio a un contatto offline resta su questo PC, appare sbiadito con una striscia arancione e “Non ancora inviato”, ed è conservato (cifrato) anche se chiudi ScreepT; parte quando il contatto è online.
- Aiuto > Informativa sulla privacy apre l’informativa del sito e la guida ha una nuova sezione, “Privacy: cosa esce dal tuo PC”.

### Improved
- Chat sicura: il titolo della finestra mostra il tuo nome pubblico e la barra di stato avvisa quando un contatto cambia il suo. Il nuovo nome è aggiornato subito anche sul server.
- Chat sicura: i file ricevuti contano come non letti, come i messaggi della chat aperta mentre la finestra è dietro le altre.
- Chat sicura: le conversazioni salvate vengono scritte su disco ogni 30 secondi, così un crash fa perdere quasi nulla.

## 0.9.120 - 2026-12-19

> Novità: nome e immagine nella chat, notifiche, eliminazione dei messaggi, più plugin in un colpo

### New
- Chat sicura, Il mio profilo: scegli il nome e l'immagine che vedono i contatti. L'immagine può pesare fino a 1 MB; una più grande viene compressa in JPEG da sola e si usa quella compressa. I contatti si aggiornano da soli, salvo che tu li abbia rinominati (lascia vuoto il nome nei Dettagli per tornare a seguire il loro).
- Chat sicura, notifiche: con la finestra non in primo piano il pulsante della barra lampeggia e un piccolo pop-up mostra chi ha scritto; un pallino rosso sull'icona segnala i messaggi non letti. Si disattivano in Impostazioni.
- Chat sicura: la casella “Sempre in primo piano” tiene la finestra sopra le altre.
- Chat sicura: puoi eliminare i tuoi messaggi, solo per te o per tutti (per i testi, e solo se il contatto è online).
- Gestione plugin: una casella su ogni riga e “Applica selezionati” installano, aggiornano e rimuovono più plugin in un colpo. Ogni plugin va per conto suo: uno che fallisce viene segnalato con un avviso e gli altri proseguono. Le modifiche valgono al prossimo avvio.

## 0.9.119 - 2026-12-19

> Novità: chat di gruppo, una chat che si spiega da sola e somiglia a ScreepT, un arresto d'emergenza, un avvio più rapido e solido

### New
- Chat sicura, gruppi (beta): fino a 8 persone, end to end, senza server di mezzo. Il pulsante "Gruppi..." della chat crea un gruppo, invita tramite testo o codice QR e ci si unisce tramite un qualsiasi membro. Ogni modifica del gruppo (chi entra, chi esce, cambi di chiave) è un evento firmato, quindi ogni membro vede lo stesso gruppo. Chi entra può chiedere i messaggi precedenti: serve l'accordo di metà dei membri; le richieste successive richiedono fino a 4 approvazioni. Chi toglie la spunta a "Conserva questa chat" esce dal gruppo e perde i messaggi, e per rientrare servono metà dei membri. Un gruppo può usare un relay (Dettagli > relay) per raggiungere membri che non sono mai online insieme: conserva solo eventi firmati, mai chiavi, ma è TCP semplice, quindi vede chi gli parla.
- Le firme di gruppo sono post-quantistiche: ECDSA P-256 e ML-DSA-65 (FIPS 204) insieme, entrambe devono essere valide. ML-DSA è scritto dentro ScreepT, senza nuove librerie, e verificato con i vettori di test ufficiali NIST; non è stato revisionato da nessun altro.
- Un pulsante "?" nella chat apre la nuova sezione della guida "Chat sicura: come funziona la cifratura e come usarla", anche nella guida e nel README.
- Arresto d'emergenza: tieni premuto Ctrl+Shift+Alt e premi F4 quattro volte entro 3 secondi per chiedere a ScreepT di terminare. Un piccolo watcher separato mostra la domanda nello stile dell'app e termina il processo se confermi.

### Improved
- La chat ha un aspetto proprio, più vicino alla home page: schede piatte con una striscia laterale per chi ha scritto, accento menta, avatar in quadrati arrotondati, meno simile a un messenger.
- I messaggi come "bisogna essere online per ricevere file" compaiono come una fascia colorata in basso (rosso per errori, ambra per avvisi, verde per operazioni completate) che scompare da sola o con la sua croce, con colori mescolati al tema così si legge con ogni aspetto.
- Allegati: se il contatto non è online, ScreepT lo dice prima che si apra il selettore di file, non dopo che hai scelto un file.
- Contatti chat: menu del tasto destro con Dettagli e Rimuovi contatto, cursore a mano sui pulsanti e cursore di testo nei campi, e un contatto che cambia IP si riconnette da solo.
- Lo strumento scelto per l'avvio (Editor di file e simili) si carica prima che compaia la home page; le finestre non appaiono più senza stile per un istante quando si aprono.
- L'avvio su Linux e Mac è più solido: un controllo accessorio che fallisce non blocca più l'avvio.
- LogSearch: i campi data mostrano il formato con ore, minuti e secondi, e il filtro li rispetta.
- Editor di file: le schede con PDF o immagini si ricaricano quando il file cambia su disco, e l'editor è più veloce con molti file aperti.

### Fixed
- Il cursore "caricamento" poteva restare sullo schermo dopo aver aperto il Crypter.

## 0.9.118 - 2026-12-18

> Novità: chat P2P sicura (post-quantum), forme e velocità delle animazioni in Image Studio, un Crypter a sei modalità

### New
- Chat sicura (beta), in Various: due persone parlano direttamente, end to end, senza alcun server in mezzo. Il primo contatto è un invito (testo o codice QR) con un numero di sicurezza da confrontare; poi il contatto viene ricordato e si riconnette da solo. L'handshake unisce X25519 e ML-KEM-768 (post-quantum). I testi possono avere **grassetto**, *corsivo* e `codice`, e un testo scritto mentre l'altro è offline parte quando torna. Funziona nella stessa rete, via IPv6, con UPnP, o tramite un relay tuo (`scpt crypt relay`) e un proxy SOCKS5 facoltativo. I contatti restano cifrati con la tua chiave nella cartella delle chiavi; le conversazioni solo in memoria. Non è stata rivista da terzi.
- CreepT > Keys... apre da solo la finestra della tua coppia di chiavi e dei contatti, non solo dal Crypter.

### Improved
- Sei modalità tra cui scegliere: Sicura AES-256, Sicura AES-128, Maximum, Ultra, Chiavi pubbliche e Personalizzata. L'immagine chiave ora è un'opzione delle modalità con password ("Con immagine chiave"), e le modalità Legacy compaiono solo quando c'è un file vecchio da aprire. Servono solo ad aprire file vecchi, e lo dicono quando le scegli.
- I file cifrati contengono un key commitment: un file si apre con una sola chiave, e una password sbagliata viene rifiutata prima di decifrare qualsiasi cosa. I file cifrati da questa versione non si aprono con la 0.9.117 o precedenti; quelli fatti con le versioni precedenti continuano ad aprirsi.
- Le cartelle cifrate file per file, e gli zip di file cifrati, ricordano nomi e numero dei file: i file rinominati o scambiati tornano col nome originale, quelli mancanti o estranei vengono segnalati.
- Cifrando una cartella, un avviso segnala i link che portano fuori da essa: anche ciò a cui puntano verrebbe cifrato.
- I file del programma non firmati, o diversi da quelli firmati, fermano ScreepT all'avvio e l'installazione di un aggiornamento, senza "continua comunque". Le build dell'autore partono con la variabile d'ambiente SCREEPT_DEV.
- La modalità Chiavi pubbliche ora è post-quantum: le nuove coppie di chiavi uniscono X25519 e ML-KEM-768 (lo standard post-quantum NIST, FIPS 203), poi AES-256-GCM e ChaCha20-Poly1305 come prima. Dove: Crypter, modalità Chiavi pubbliche, pulsante Keys... Le chiavi nuove sono ibride da sole. Le chiavi fatte da versioni precedenti mostrano "Post-quantum protection: off" e un pulsante Add post-quantum protection: crea una nuova chiave pubblica da dare a chi ti manda file; i file già ricevuti si aprono ancora e una copia datata del vecchio file di chiavi resta nella stessa cartella. Un file è ibrido solo se tutti i destinatari hanno una chiave post-quantum (la finestra lo dice prima di cifrare). File e chiavi con la parte post-quantum non si aprono nella 0.9.117 o precedenti. Le modalità con password non richiedono nulla: usano solo crittografia simmetrica.
- Image Studio, animazioni: ogni sezione può avere la sua forma (coseno, seno, lineare, scalini, iperbole, radice, quadrato, dente di sega) e la sua velocità (da x 1/4 a x 4), con un piccolo grafico di come l'effetto si muove lungo il ciclo. In Psichedelia la forma è la velocità della rotazione.
- Image Studio, esportazione: accanto a Esporta una lista sceglie Immagine o Animazione. La finestra dell'animazione mostra una casella per sezione, spuntata dove c'è qualcosa di impostato, con la dimensione stimata del file. Il pulsante Esporta animazione non c'è più: non serve più avere un'animazione attiva per esportarla.
- Image Studio, Psichedelia: lo slider Strength ora si chiama Opacity e un nuovo slider Distortion riduce ogni distorsione (forma, curvatura, torsione, onde, zoom, RGB split) rispetto al massimo: al 10% hanno un decimo della loro ampiezza.
- Image Studio, anteprima: una lista Veloce / Bilanciata / Nitida decide quanto presto e quanto grezzo è il primo sguardo. Con immagini grandi ogni modifica mostra subito una bozza e poi l'immagine completa; la dimensione del file viene stimata solo a immagine pronta.

### Fixed
- Una cifratura interrotta poteva lasciare un file troncato che sembrava cifrato. Ora il risultato prende il suo nome solo quando è completo.
- I dati nascosti in un'immagine lasciavano tracce visibili confrontando più immagini fatte con la stessa password. Le immagini fatte con le versioni precedenti si aprono ancora.
- In Image Studio l'animazione si bloccava mostrando l'immagine a schermo intero. Ora continua a muoversi.

## 0.9.117 - 2026-12-16

> Correzioni: note di rilascio dopo un aggiornamento, plugin nella verifica di autenticità, il pulsante Vault al suo posto

### Improved
- Il pulsante Vault è accanto al campo password, vicino al generatore di password, nel Crypter e nel File Editor. Non è più dentro il generatore.
- Quando la lista dei plugin viene rifiutata perché non è firmata, il messaggio lo dice.

### Fixed
- Le note di rilascio di una nuova versione non venivano mostrate dopo un aggiornamento. Ora compaiono una volta, dopo il controllo aggiornamenti all'avvio.
- Le librerie installate dai plugin facevano risultare l'applicazione alterata in Aiuto > Verifica che questa copia sia autentica. Ora sono elencate a parte.

## 0.9.116 - 2026-12-16

> Novità: un vault per le password, un visualizzatore office, un media player più ricco e aggiornamenti firmati

### New
- Vault delle password (Strumenti > Vault, Alt+Shift+V): accessi, password, note e immagini chiave in un vault cifrato che si apre con una passphrase principale, con esportazione e importazione. I campi password hanno un pulsante Vault per compilarli da lì.
- Visualizzatore office (Strumenti, Alt+Shift+F, o come tab dell'editor): legge file docx, odt, xlsx e ods, modifica csv e tsv. A capo automatico per i documenti.
- Media player: coda, ripetizione, velocità, controlli a schermo intero, volume con la rotellina ed esportazione di una sezione del file scelta con uno slider.
- Gli aggiornamenti automatici vengono installati solo se firmati dall'autore di ScreepT.
- Aiuto > Verifica che questa copia sia autentica: confronta i file di programma con l'elenco firmato dall'autore, per accorgersi di file alterati o corrotti.

### Improved
- Il generatore di password aperto dal vault, dal File Editor o dal Crypter ha il pulsante Inserisci, che compila il campo.
- Crypter: i file decifrati temporanei stanno nella tua cartella dati privata e non più sul Desktop, e vengono sovrascritti prima di essere eliminati.
- Nuove scorciatoie per gli strumenti: Media player Alt+Shift+A, Convertitore multimediale Alt+Shift+B, Spazio su disco Alt+Shift+G. Nuove icone per LogSearch, Vault delle password e Key Image Vault.

### Fixed
- Crypter: un'operazione su più file poteva risultare riuscita anche se alcuni erano falliti. Ora i file falliti sono elencati.
- L'importazione di un'immagine chiave non PNG non funzionava.
- Le note di rilascio potevano ricomparire per una versione più vecchia dell'ultima vista.

## 0.9.115 - 2026-12-16

> Novità: un voto di sicurezza per ogni modalità del Crypter, i file generati a portata di mano e lo spazio su disco che si aggiorna da solo

### New
- Crypter: ogni modalità ha un voto di sicurezza da 1 a 10 (strati di cifratura, hashing della password, immagine chiave, nascondi in immagine). Le modalità sono ordinate dalla più forte alla più debole, una password debole abbassa il voto e la tab Guida spiega la scala.
- Crypter: nuova tab File generati con le cartelle create da Creept e DeCreept nella sessione. Tasto destro per aprire un file decifrato in ScreepT o la sua cartella come workspace, oppure per aprire decifrato nel File Editor un .scpt protetto da password (salvando si ricifra). Da lì i file si trascinano nelle due liste.
- Spazio su disco: file e cartelle creati o eliminati vengono rilevati a finestra aperta, e una barra in alto mostra spazio usato e libero di ogni disco.
- Un pulsante accanto al campo password, nel Crypter e nel File Editor, apre il generatore di password.

### Improved
- Crypter: liste separate per i file da cifrare (a sinistra) e da decifrare (a destra); guida, output, dizionario immagini, anteprima e log sono tab al centro.
- Crypter: a fine operazione i risultati si vedono in ScreepT, senza aprire Esplora file. Creept ricorda l'ultima cartella di destinazione, DeCreept mai. Niente più avviso per ogni file aggiunto.
- Spazio su disco: avanzamento della scansione e percentuali delle cartelle più chiari.

### Fixed
- Aprire un dialog dei file poteva lasciare il tema scuro applicato a metà.
- Modificando nel File Editor un file cifrato con a capo Windows, al salvataggio le righe potevano spezzarsi.

## 0.9.114 - 2026-12-16

> Migliorato: domanda compatta prima di installare un aggiornamento

### Improved
- La domanda che chiede se fare un backup dell'installazione attuale prima di un aggiornamento ora è compatta e su più righe, invece di una riga larga quanto lo schermo.

## 0.9.113 - 2026-12-15

> Corretto: aggiornamenti e download dei plugin non si fermano più al 100%

### Improved
- Le finestre di download mostrano l'avanzamento reale: testo "Downloading..." e barra che segue i byte ricevuti, mai al 100% prima che il file sia completo.
- Le connessioni al server degli aggiornamenti si arrendono dopo 30 secondi invece di attendere all'infinito (VPN, proxy).

### Fixed
- Aggiornando ScreepT o un plugin, a volte si restava fermi al 100% finché la finestra di avanzamento non veniva chiusa a mano.
- Un download fallito o interrotto è segnalato come errore e il file parziale viene eliminato, invece di sembrare completato.
- Installando un plugin con checksum non verificabile: "No" ora annulla l'installazione e "Sì" la esegue (prima era il contrario).
- Un file di plugin appena controllato poteva restare bloccato su Windows e non essere sostituito da un aggiornamento.
- I messaggi "server non raggiungibile" e "aggiornamenti non disponibili" vengono di nuovo mostrati scaricando un aggiornamento.

## 0.9.112 - 2026-12-13

> Novità: anima le immagini ed esportale in GIF o video

### New
- Image Studio: Anima in Ritaglio, Regolazioni, Effetti, Filtri, Psichedelia, Ruota e rifletti, Bordo e testo, con anteprima dal vivo.
- Image Studio: Esporta animazione salva una GIF, o un video (MP4, MKV, MOV, WebM, AVI) con il plugin Formati multimediali e FFmpeg. Scegli animazioni, durata, fotogrammi al secondo e dimensione, e vedi il peso stimato del file.
- Image Studio: trascina il pannello laterale per allargarlo, riducilo a una striscia e riaprilo.

### Improved
- Salvando o esportando su un file esistente puoi sovrascriverlo, usare un nuovo nome numerato o annullare.
- Gli avvisi di un plugin sono mostrati prima di scaricarlo o aggiornarlo.

### Fixed
- Lettore multimediale: i video grandi non restano più su un'immagine ferma mentre si sente l'audio (aggiorna il plugin Formati multimediali alla 1.0.1).
- Image Studio: elenchi e campi non sono più tagliati nel pannello laterale.
- Image Studio: esporta e salva non rispondono più "file non trovato" per un nome di file nuovo.
- Modalità scura: i testi non diventano più scuri dopo aver aperto una vista HTML.

## 0.9.111 - 2026-12-13

> Novità: un lettore multimediale e un convertitore anche in blocco

### New
- Lettore multimediale (Strumenti > Lettore multimediale, o come tab dell'editor di file): riproduci, pausa, avanzamento, volume, schermo intero, trascinamento.
- Convertitore multimediale (Strumenti > Convertitore multimediale): uno o più file in un altro formato, con avanzamento e annullamento; gli originali non vengono mai sovrascritti.
- Integrati: i formati noti a Java (WAV, AIFF, AU, MIDI, GIF animate e le immagini comuni).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC e altri arrivano con il plugin Formati multimediali (FFmpeg), pubblicato a parte.

## 0.9.110 - 2026-12-13

> Psichedelia e annulla/ripeti in Image Studio, una barra degli strumenti che segue la tab in primo piano e l’OCR di nuovo funzionante

### New
- Image Studio: sezione Psichedelia (modalità Classic e Nerd): caleidoscopio, mandala infinito, tunnel, vortice, liquido, bolle di vetro e pieghe frattali, con controlli dal vivo, Anima e Sorprendimi.
- Image Studio: annulla e ripeti le modifiche (Ctrl+Z, Ctrl+Y o Ctrl+Shift+Z, e due pulsanti).

### Improved
- Editor: la barra degli strumenti segue la tab in primo piano: nelle tab dei visualizzatori restano solo le funzioni che valgono lì, e Immagine in testo e PDF in testo partono dal file mostrato.
- Image Studio: filtri più veloci.

### Fixed
- Immagine in testo e PDF in testo (OCR) non funzionavano.
- Menu Plugin: viene riempito prima di aprirsi.
- Le tab dei visualizzatori non mostrano più la striscia dei numeri di riga.

## 0.9.109 - 2026-12-13

> Cerca e sostituisci in un unico strumento con i risultati a colpo d’occhio sulla mappa e uno storico a tab, CreepT più ordinato, LogSearch più ricco e solo dimensioni cartelle nell’Utilizzo disco

### New
- Utilizzo disco: "Solo dimensioni cartelle", solo l’albero con la dimensione di ogni cartella e sottocartella.
- Utilizzo disco: una cartella che ne contiene di già scansionate ne riusa le dimensioni; una già inclusa viene mostrata nell’albero.
- Editor: Cerca e sostituisci nel file corrente, in un unico strumento: ogni corrispondenza è evidenziata nella mappa del documento, che si apre da sola. Le righe con una corrispondenza sono colorate nella mappa e le tacche a lato mostrano dove si trovano in tutto il file: un clic porta lì.
- Editor: "Mostra risultati nel pannello" elenca le corrispondenze del documento corrente o di tutti quelli aperti, raggruppate per file sotto l’editor; un clic porta al punto. Sostituisce la finestra Trova tutto.
- LogSearch: selezione libera del testo col mouse (parte di una riga o più righe, doppio clic per la parola), sopra le righe evidenziate; Ctrl+C copia il testo selezionato.
- LogSearch: clic destro sulla selezione per cercarla, escludere le righe che la contengono o darle un’etichetta colore (6 colori, in entrambe le viste).
- LogSearch: copia delle righe con i loro numeri.
- LogSearch: ricerche recenti con la freccia giù o un clic sulla lente.
- Editor: ogni ricerca mostrata nel pannello risultati resta come tab: la puoi fissare, rinominare o chiudere per tenere a portata più risultati. Lo storico dura finché ScreepT è aperto: i file temporanei vengono cancellati all’uscita e i risultati di documenti decifrati non vengono mai scritti su disco.

### Improved
- Aggiornate le librerie di terze parti con problemi di sicurezza noti (jsoup, Rhino).
- CreepT: pannello più chiaro e compatto: sezioni con titolo, Creept a sinistra e DeCreept a destra con ciò che manca per ciascuno, pannelli laterali a riquadri, colori che seguono il tema scelto.
- Editor: la mappa del documento aperta da una ricerca si chiude con la finestra di ricerca o con il pannello risultati; una mappa aperta da te resta.

## 0.9.108 - 2026-12-11

> Spazio su disco mostra in pochi secondi cosa riempie i dischi, ScreepT parla la tua lingua e l'editor si adatta a ogni larghezza di finestra

### New
- Spazio su disco (Strumenti > Spazio su disco): i file più pesanti delle cartelle o dei dischi scelti mentre la scansione procede, lo spazio per tipo di file, le cartelle per peso, ricerca per nome ed eliminazione definitiva dei file selezionati. Le cartelle si aggiungono anche trascinandole.
- Velocità di Spazio su disco: Base, Bilanciata, Veloce e Ultra. Con i diritti di amministratore Ultra legge i dischi NTFS interi direttamente dalla MFT: un C: intero in circa 6 secondi, anche a disco freddo. Velocità di scansione attuale, ultima, media e massima, in file/s o byte/s.
- Nascondi in un'immagine: i dati troppo grandi per l'immagine possono essere distribuiti, dopo conferma, su più copie della stessa (servono tutte per recuperarli).
- Selettore della lingua nel launcher: si apre con la lingua scelta in ScreepT e la scelta vale per entrambi.
- La licenza e le condizioni d'uso sono mostrate nella lingua scelta (fa fede il testo inglese), con la scelta della lingua sulla finestra di accettazione.
- Note di rilascio nella lingua scelta, dalla versione 0.9.98.
- Toolbar dell'albero dei file: menu workspace, ordine e vista, blocco e filtro. Di default i file più recenti sono in cima.
- Ctrl +, Ctrl - e Ctrl 0 cambiano lo zoom dell'editor.

### Improved
- Il File Editor si adatta alla larghezza della finestra: le barre vanno a capo invece di essere tagliate.
- Nelle finestre strette i dettagli di memoria e Java nella barra dei menu si nascondono e ricompaiono appena ci stanno.
- Tradotti molti altri testi dell'interfaccia e del launcher.
- La dimensione dell'interfaccia è Small di default, anche per chi era ancora su Medium. Mini, Big, XXL e Custom restano.
- "Remove spaces" passa a Ctrl+Alt+-.

### Fixed
- I testi cinesi non mostrano più una barra rovesciata di troppo.
- Opzioni del launcher: i pulsanti non si accavallano più nelle lingue più lunghe.
- Albero dei file: cartelle aperte e selezione vengono ripristinate correttamente.
- Nessun segno sui file senza a capo finale, né sulla riga del BOM.

## 0.9.107 - 2026-12-10
> L'aiuto dove sei: un "?" che apre proprio la pagina giusta della guida, un how-to per ogni comando scpt e chiavi pubbliche più chiare

### New
- Un "?" blu accanto alla puntina (o F1) apre la parte della guida dedicata alla pagina in cui ti trovi; le finestre degli strumenti hanno il proprio. Esc lo chiude.
- How-to della riga di comando: una pagina per ogni comando scpt, con opzioni ed esempi da copiare; da Help > Command line (scpt) o dal "?" della Shell.
- Chiavi pubbliche: "Ripristina da backup..." rimette al suo posto una chiave privata salvata in backup, "Apri nel file system" ne mostra la cartella e un riquadro spiega come tenerla al sicuro.

### Improved
- CreepT: scegli prima la modalità, poi compare solo ciò che serve: "Keys..." con Public keys, nessuna password per la sola key image, "Key password" per aprire i file che ti hanno inviato.
- La finestra Keys è in tre passi e dice chi potrà aprire il prossimo file; puoi spuntare più persone.
- Campo password di CreepT leggibile con il tema scuro e con quello chiaro; la riga della robustezza parla come il Password Generator, Mr. Robot compreso.
- Traduzione italiana del Password Generator, dell'Hash Checker, delle righe di stato di CreepT e dei messaggi di Keys.
- Key Image Generator: tipi di immagine leggibili, testi più chiari. Image Studio: "Before" ora è "Originale". I pulsanti della riga di comando dicono cosa modificano nel PATH.

### Fixed
- Intestazione della Shell: "Interattivo" non si sovrappone più all'elenco e in modalità interattiva i pulsanti restano uniti a sinistra.
- Search in files: le sue etichette seguono la lingua di ScreepT, non quella di Java.
- Testi tagliati in Image Studio, nell'Hash Checker e sui pulsanti di CreepT.
- scpt hash -c legge i file di checksum salvati da PowerShell (UTF-16); l'esempio di scpt log --help ha gli argomenti nell'ordine giusto.

## 0.9.106 - 2026-12-08
> L'editor diventa grande: cursori multipli, macro con nome, stampa, linguaggi tuoi, segnalibri e scorciatoie che puoi cambiare

### New
- Cursori multipli: Ctrl+Shift+click aggiunge un cursore; digitazione, incolla, Backspace, Delete, Enter e frecce agiscono su tutti, Esc torna a uno solo. Alt+N seleziona l'occorrenza successiva della parola selezionata, così puoi scrivere su tutte insieme (un solo Ctrl+Z annulla).
- Macro con nome: Ctrl+F9 registra, F9 esegue l'ultima; Text > Macros... le salva con un nome, ne esegue una N volte (un solo Ctrl+Z annulla), le assegna un tasto o la elimina.
- Text > Insert numbers...: 1, 2, 3... (primo numero, passo, righe per numero, base 10/16/8/2, zeri iniziali) su una selezione a colonna (Alt+trascinamento), sui cursori o sulle righe selezionate.
- Stampa: Ctrl+P (o Text > Print...) stampa su una stampante o in PDF, nero su bianco con i colori del linguaggio, anche con il tema scuro.
- Linguaggi utente: Text > User languages... definisce un tuo linguaggio (estensioni, due gruppi di parole chiave, commenti di riga e di blocco, stringhe); i file con quelle estensioni si aprono con esso, Apply to this tab lo applica al testo corrente.
- Segnalibri: un clic nel margine o Ctrl+F2 segna una riga con una bandierina blu, F2 / Shift+F2 saltano al successivo / precedente.
- Trova tutto: la finestra Find elenca ogni corrispondenza con la sua riga; doppio clic o Enter ci va. Vai al simbolo: Ctrl+Shift+O elenca funzioni, classi e titoli del file.
- Text > Keyboard shortcuts...: cambia i tasti delle azioni dell'editor; restano anche dopo il riavvio.

### Fixed
- Tipi di file: .asm si apriva come assembler 6502, .json come JSON con commenti e .yml come Dockerfile; ora 6502 è .a65, JSON con commenti è .jsonc e Dockerfile è .dockerfile (o il file di nome Dockerfile)
- Ctrl+Del (cancella testo) nell'editor eliminava anche il resto della riga
- Copia e incolla: quando un altro programma teneva occupati gli appunti, la copia poteva fallire con un errore; ora riprova per un momento

## 0.9.105 - 2026-12-07
> Una riga di comando per ScreepT: scpt <tool> cerca in file e log, cifra, modifica immagini e crea password da qualsiasi terminale; l'avvio all'accesso ora funziona su Linux e macOS

### New
- Riga di comando: scpt <tool> [options] esegue gli strumenti di ScreepT da qualsiasi terminale, senza aprire la finestra. scpt --help elenca gli strumenti, scpt <tool> --help ne spiega uno. Strumenti disponibili finora: scpt search (ricerca nei file, il motore di Search in files), scpt log (ricerca in un file di log enorme per parole, livello e giorni, il motore di LogSearch), scpt pass (password casuali e robustezza delle password), scpt crypt (cifra e decifra con il motore del Crypter: password digitata a un prompt nascosto, mai nel comando; chiavi pubbliche, key image, occultamento in un'immagine), scpt image (modifica, converte e pulisce le immagini con il motore di Image Studio: ridimensionamento, filtri, rimozione dei metadati senza perdita di qualità), scpt hash (md5, sha1, sha256, sha512 nel formato di sha256sum, con verifica), scpt text (conversioni di maiuscole/minuscole e identificatori, base64), scpt path. Guida: 2.18.
- Aggiungi scpt al PATH dalla shell: il nuovo pulsante console nell'intestazione della finestra della shell (e del pannello shell) apre la finestra Command line con Add to PATH, Update PATH, Remove from PATH e la guida. Lo stesso da terminale: scpt path add|remove|status. Windows: PATH utente (senza diritti di amministratore); Linux e macOS: ~/.local/bin/scpt. I terminali di ScreepT hanno già scpt.

### Improved
- screept-search ora è scpt search (i launcher screept-search.bat e screept-search.sh sono sostituiti da bin/scpt.bat e bin/scpt).

### Fixed
- Avvio all'accesso su Linux e macOS: ScreepT ora parte tramite il proprio ScreepT.sh con una voce del tuo utente (cartella autostart o LaunchAgent), senza diritti di amministratore; prima provava a scrivere in /etc/init.d, che su un desktop non fa nulla
- Compressione zip di una cartella (strumenti di aggiornamento, rilascio): una cartella vuota lasciava il file zip bloccato su Windows e la finestra di avanzamento poteva ogni tanto bloccare lo strumento

## 0.9.104 - 2026-12-06
> Template a portata di mano: Ctrl+T apre un pannello con ricerca vicino al cursore, Ctrl+Shift+T salva la selezione come template

### New
- Pannello Templates: [Ctrl + T], il pulsante Templates o clic destro > Insert template apre un pannello vicino al cursore. Scrivi per filtrare (nome, iniziali o testo), frecce per muoverti, Enter o clic per inserire. Un'anteprima mostra il template, quelli usati più di recente sono in cima.
- [Ctrl + Shift + T] o clic destro > Save selection as template: scrivi un nome, premi Enter. Rinomina (F2), elimina, modifica in una scheda, importa un file e apri la cartella dallo stesso pannello, senza finestre di dialogo.
- Variabili dei template: ${cursor} posiziona il cursore, ${selection} racchiude il testo selezionato, più ${clipboard}, ${date}, ${time}, ${datetime}, ${file} e ${user}. Le righe inserite mantengono l'indentazione della riga.
- Parole scorciatoia: scrivi per esempio "html", premi [Ctrl + T] ed Enter sostituisce la parola con il template corrispondente.

### Improved
- La vecchia finestra di gestione dei Templates è sostituita dal nuovo pannello.
- La guida italiana è aggiornata come quella inglese.
- Logging più veloce e interni più leggeri: codice inutilizzato rimosso dalle librerie comuni, traduzione dell'interfaccia divisa in parti più piccole e completamente testate.

### Fixed
- Gestione di Esc nelle piccole finestre popup: il rilascio di un tasto qualsiasi le chiudeva, ora lo fa solo Esc.
- Il popup di anteprima CRLF dell'editor poteva chiudersi da solo muovendo il mouse e lasciava listener residui a ogni apertura.
- Duplicare l'ultima riga di un file produceva "abcabc"; duplicare verso l'alto più righe selezionate le inseriva dentro la selezione.
- Le icone trasparenti diventavano nere in alcune finestre di dialogo.
- Il trascinamento della finestra di avanzamento dell'aggiornamento ignorava il secondo monitor.
- Monitoraggio dei file: nuovi file segnalati più volte, eliminazioni nella cartella del Key Image Vault ignorate, crash quando la cartella monitorata non esiste.
- La ricerca per nome file si fermava sulle cartelle non leggibili; i file di impostazioni con commenti perdevano al salvataggio le chiavi appena aggiunte.
- Informazioni hardware: memoria GPU con decimali mostrata in modo errato; sistemi x86_64 rilevati come a 32 bit.
- File di log dell'updater standalone scritto con il charset di sistema invece che in UTF-8; messaggi persi quando il logger falliva.
- Aiuto delle opzioni: passando da un'opzione con la scheda aperta a un'altra, la nuova scheda poteva restare chiusa.
- Proprietà del file: l'hash di alcuni file era troncato, le immagini enormi mandavano in overflow la dimensione, le date future mostravano "now".
- Finestra Find: la casella "Mark All" non mostrava il vero stato iniziale.
- Colori della sintassi: grassetto/corsivo scelti per uno stile senza un proprio font andavano persi senza avvisi.
- Selezione a colonna (rettangolare): sostituendo una selezione normale veniva rimosso il testo sbagliato, e senza nulla di selezionato compariva un errore.
- Gestore dei plugin: chiudendo la finestra durante l'installazione di un plugin si chiudeva comunque (la domanda arrivava dopo); la colonna "Description" era intitolata "DeScreepTion"; l'intestazione della tabella poteva andare in errore quando l'elenco veniva ricostruito sulla stessa tabella.

## 0.9.103 - 2026-12-05
> Alt+F4 tre volte chiude ScreepT anche quando è bloccato, la finestra principale compare solo quando è pronta e i segni delle righe modificate sono esatti sui file Windows

### New
- Chiusura di emergenza: [Alt + F4] tre volte di fila chiude ScreepT anche quando non risponde più (anche sulla finestra "Non risponde" di Windows): prima vengono eliminati i file temporanei decifrati. Quando ScreepT risponde, compare la solita domanda di chiusura.
- Un modo nascosto per ascoltare un tema di avvio nuovo di zecca nella home page (vedi l'elenco degli easter egg).

### Improved
- Avvio: la finestra principale compare massimizzata solo quando è pronta, con una breve dissolvenza in entrata, invece di una finestra piccola o bianca durante il caricamento.
- Segni delle righe modificate: dopo un salvataggio i segni delle modifiche salvate restano visibili, attenuati, fino alla modifica successiva.
- Oltre 140 messaggi delle finestre di dialogo (Image Studio, Quick Notes, gestore dei plugin, alberi dei file, monitor dei file, configurazione e altro) ora sono tradotti in tutte le lingue.
- Finestra principale, menu e avvio divisi in parti più piccole con i propri test: stesse funzioni, meno dipendenze nascoste.

### Fixed
- File editor: nei file con fine riga Windows, uno spazio digitato a fine riga segnava la riga successiva come nuova e poteva aggiungere una riga vuota al salvataggio.
- Segni delle righe modificate: una modifica tra due righe uguali veniva mostrata come riga nuova, spostata di una riga.
- Ricerca file: nel nome del file ora solo * e ? sono caratteri jolly; punti, parentesi e altri simboli vengono cercati così come sono.
- "Replace spaces with tabs" non aggiunge più una riga alla fine del testo.
- Selettore colore: il campo HSB spostava leggermente il colore (valori arrotondati e, con alcune lingue, la virgola decimale).
- La parte destra del titolo della finestra accumulava spazi in più e andava in errore con titoli brevi.

## 0.9.102 - 2026-12-05
> Il file editor mostra accanto ai numeri di riga cosa è cambiato dall'ultimo salvataggio, confronta il testo con il file salvato in JMeld e formatta il codice in tutti i linguaggi comuni con un solo tasto

### New
- File editor: la colonna dei numeri di riga segna le righe cambiate dall'ultimo salvataggio: blu per le righe modificate, verde per quelle nuove, un segno rosso dove sono state rimosse delle righe. Funziona su ogni scheda di testo (non su file cifrati, visualizzatori, modalità tail e file oltre 8 MB) e lavora in background.
- File editor: "Compare with saved file" nel menu del clic destro e nella barra degli strumenti apre JMeld con il file su disco e il testo della scheda (visibile quando è installato il plugin Code Comparator).
- File editor: il pulsante Format nella barra degli strumenti e Ctrl+Shift+F formattano le righe selezionate, o tutto il testo, con un solo annulla: JSON, XML e HTML, SQL e PL/SQL, Java, JavaScript, C, C#, CSS e gli altri linguaggi con parentesi graffe, Lua, Bash, Batch, Visual Basic e Delphi; per Python, YAML e Markdown c'è una pulizia di spazi e righe vuote.
- Un breve suono di avvio, generato ogni volta da capo a ogni avvio (General Options > Startup sound, volume dal volume generale). Tutti gli altri suoni dell'applicazione sono stati rimossi.

### Improved
- Finestra principale, avvio e file editor riscritti in parti più piccole e documentate: stesse funzioni, meno thread (un thread di salvataggio automatico invece di due) e voci di menu che non restano mai bloccate dopo un errore.
- Finestre di dialogo: le correzioni di Esc e del focus ora sono attive in ogni finestra di dialogo di ScreepT; i messaggi informativi non mostrano più un'icona di errore.
- Crypter: un'intera cartella viene segnalata come fallita quando fallisce uno qualsiasi dei suoi file (prima contava solo l'ultimo); il motivo specifico di un errore viene conservato e mostrato.
- Puppynoid: i suoni non sono più in ritardo sul gioco e l'impostazione del suono non cambia più da sola a ogni nuovo livello.

### Fixed
- File editor: "Chiudi tutto" dopo un "Annulla" non chiudeva più; con due pannelli la domanda di salvataggio poteva salvare la scheda in primo piano e chiudere quella modificata, perdendone le modifiche.
- File editor: un'apertura fallita poteva associare il file alla scheda in primo piano, così un salvataggio successivo sovrascriveva il file sbagliato; l'icona del file non compariva mai sulla prima scheda; l'occhio della modalità tail veniva copiato su ogni scheda.
- File editor: "Salva con nome" con sovrascrittura rifiutata mostrava un errore invece di annullare; la preferenza della sintassi veniva salvata con il valore precedente.
- Configurazione: "Save current configuration as default", se annullato, spostava comunque la configurazione nel file predefinito; ricarica e ripristino della configurazione proseguivano dopo un errore di lettura; l'intervallo di salvataggio automatico predefinito era di 5 millisecondi invece di 5 minuti; un file di configurazione con fine riga danneggiati non si poteva caricare.
- Crypter: i nomi dei file senza estensione prendevano un punto finale e le cartelle con un punto nel percorso ottenevano nomi sbagliati; l'AES legacy accettava una password vuota e cifrava con una chiave fissa: ora una password vuota viene rifiutata in cifratura (i vecchi file si aprono ancora).

## 0.9.101 - 2026-12-05
> LogSearch è fino a 15 volte più veloce, con un nuovo motore per le espressioni regolari e una scelta Speed da Base a Ultra: da 2 a 6 volte più veloce di klogg in ogni ricerca che abbiamo misurato

### New
- LogSearch: menu a tendina Speed nell'intestazione (Base, Balanced, Fast, Ultra) per scegliere quanta parte del PC usa una ricerca; Ultra usa tutti i thread, fino a 128, per processori molto grandi.
- Search in files: in modalità Terminal la finestra ha il pulsante di ingrandimento nella barra del titolo e il terminale riempie lo schermo.

### Improved
- Motore di LogSearch: il testo viene cercato sull'intero blocco letto, 8 byte alla volta, e vengono controllate solo le righe che lo contengono; le espressioni regolari senza una parte fissa girano su un nuovo motore che legge ogni byte una volta sola, e le alternative come ERROR|WARN cercano ogni parola. Misurato su un log di 2 GB: da 4 a 5 GB/s per il testo (da 1,6 a 2,3 volte più veloce di prima), da 2 a 5 GB/s per le espressioni regolari (fino a 15 volte più veloce), da 2 a 6 volte più veloce di klogg; i risultati sono gli stessi di prima.
- LogSearch: i thread vengono riutilizzati tra una ricerca e l'altra e i buffer di lettura sono limitati a un ottavo della memoria, così i processori molto grandi non esauriscono la memoria.

### Fixed
- ScreepT si bloccava quando Search files by name (o un file aperto da una ricerca) partiva mentre il file editor non era ancora caricato.

## 0.9.100 - 2026-12-04
> Search in files è più veloce di ripgrep su molti file e su file enormi, con una modalità terminale dentro la finestra, avanzamento e Stop ovunque e statistiche di velocità

### New
- Search in files: "Results in: Window | Terminal". Terminal apre la shell interattiva di ScreepT dentro la finestra (che si ingrandisce, e torna piccola con Window) e vi esegue la ricerca con screept-search; la shell resta aperta per le ricerche successive (la freccia su permette di modificare l'ultima, Help mostra tutte le opzioni).
- Search in files: barra di avanzamento e Stop anche nel terminale; su una console screept-search mostra una riga di avanzamento in basso, e Ctrl+C stampa ciò che è stato trovato e la percentuale raggiunta.
- Search in files: statistiche di velocità come in LogSearch (media, mediana, migliore, peggiore, per tipo, ricerche da terminale incluse) con un report HTML da condividere.
- Calculator: modalità Compound Interest (Mode > Accessories) con quattro livelli, grafico, tabella anno per anno e sensibilità.

### Improved
- Motore di Search in files: un file grande viene diviso in parti cercate da tutti i thread insieme, scansione e conteggio delle righe più veloci, le espressioni regolari girano solo sulle righe che contengono la loro parte fissa. Misurato su 2 GB: un unico file enorme 1,4 volte più veloce di ripgrep da riga di comando; 120.000 file piccoli 1,9 volte più veloce.
- Search in files: l'avanzamento segue i dati letti (fluido anche dentro un file grande); una ricerca fermata dice dove si è fermata ("Interrupted at 47% with ...").
- screept-search: help con sezioni ed esempi, --args-file, --no-progress, colori solo su una console vera, avvio più rapido.

### Fixed
- screept-search: i file enormi con moltissime righe corrispondenti potevano esaurire la memoria ed essere esclusi senza alcun errore; ora i risultati escono a blocchi e ogni problema viene segnalato (exit code 2).
- Le statistiche di velocità si aprivano dietro la finestra di Search in files.
- Search files by name falliva quando il file editor non era ancora caricato.
- Calculator: conversioni di base e di unità con numeri grandi, decimali con la virgola, testo scuro sul tema scuro.

## 0.9.99 - 2026-11-28
> ScreepT è open source (Apache License 2.0) e Search in files funziona da riga di comando a piena velocità

### New
- ScreepT è open source con licenza Apache License 2.0: puoi usarlo, studiarlo, modificarlo e condividerlo. I testi sono in LICENSE.txt e NOTICE.txt nella cartella di ScreepT; il nome e il logo restano all'autore.
- Condizioni d'uso: al primo avvio di questa versione accetti la nuova "License and Terms of Use" (Help > License le mostra di nuovo).
- Search in files da riga di comando: screept-search.bat (Linux e macOS: screept-search.sh) nella cartella di ScreepT cerca con tutti i core e senza limiti sui risultati, stampando file:line:column:text; -i, -w, -e (espressione regolare), -g (filtro sui file), -c, -l, --sort e --stats, vedi --help.
- Search in files: Run in terminal esegue la stessa ricerca da riga di comando in un terminale di ScreepT, con colori e totali alla fine; Enter la esegue di nuovo.

### Improved
- Il terminale può eseguire un programma al posto della shell, con il suo output in tempo reale e i colori.

## 0.9.98 - 2026-11-27
> Crypter: chiavi pubbliche, occultamento in un'immagine, modalità Ultra e Argon2id ovunque

### New
- Crypter: modalità "Ultra". La password diventa la chiave con Argon2id (256 MB di memoria, lo standard moderno) e i dati sono protetti da due cifrari di famiglie diverse, AES-256-GCM e ChaCha20-Poly1305, ciascuno con la propria chiave.
- Crypter: livello ChaCha20-Poly1305 e derivazione della chiave Argon2id in Options... (Custom).
- Crypter: modalità "Chiavi pubbliche" per condividere file senza condividere una password. Keys... crea la tua coppia di chiavi (la chiave privata è conservata in un file protetto dalla tua password) e conserva le chiavi pubbliche delle persone a cui invii file; ognuna di loro apre il file con la propria password.
- Crypter: nascondi i dati cifrati in un'immagine ("Nascondi in un'immagine" e "Foto..." sotto i controlli, la scelta viene ricordata). Il risultato è un PNG dall'aspetto normale; senza la password nessuno può trovare i dati. In decifratura il PNG viene riconosciuto da solo.
- File editor: la cifratura del testo usa il motore autenticato (Argon2id + AES-256-GCM): conta l'intera password, password errate e modifiche vengono rilevate, gli a capo sono mantenuti e il blocco cifrato si può incollare ovunque. I testi cifrati con le versioni precedenti si decifrano ancora.

### Improved
- Crypter: due righe sotto i controlli dicono cosa serve in questo momento a Crypt e Decrypt (file, password, key image, immagine, chiavi), con quello che manca ancora; per la decifratura leggono i file selezionati, così dicono quale file richiede la key image o la tua chiave privata.
- Crypter: le modalità Legacy ora decifrano soltanto i vecchi file (la cifratura con esse viene rifiutata, indicando il motivo).
- Crypter: le modalità Secure usano Argon2id (64 MB) invece di PBKDF2: molto più difficile da attaccare, e i file si aprono più velocemente. I file precedenti si aprono come prima.
- Crypter: password e chiavi vengono cancellate dalla memoria in modo molto più accurato (SHA-2/HMAC/PBKDF2 proprie con buffer cancellabili, niente più copie della password lasciate dai campi password).
- Password generator: suggerisce 20 caratteri; solo le modalità Legacy sono limitate a 16.

### Fixed
- Crypter: "Zip of encrypted files" ora mantiene le cartelle vuote.
- Crypter: un archivio di cartella danneggiato (.dir.scpt) mostra l'errore reale e non lascia mai file residui.
- Crypter: su una nuova installazione (senza ancora la cartella del dizionario delle key image) veniva scritto un errore nel log ogni secondo.
