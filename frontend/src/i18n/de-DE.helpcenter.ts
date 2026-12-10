/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
export default {
        title: 'Help Center',
        link: 'Hilfe',
        adminHelp: 'Admin Hilfe',
        stationHelp: 'Wach Hilfe',
        clusterHelp: 'Verband Hilfe',
        search: 'Hilfe durchsuchen...',
        noSearchResults: 'Keine Ergebnisse gefunden.',
        notLoggedIn: 'Du bist nicht angemeldet. Wähle eine Rolle, um die passende Ansicht zu sehen.',
        stationMoved: {
            title: 'Wache verschoben',
            subtitle: 'Was es bedeutet, wenn die Wache umgezogen ist.',
            whatIs: 'Was ist passiert?',
            whatIsText: 'Diese Wache wurde mit allen Daten auf eine andere Ember-Instanz übertragen. Auf dieser Instanz bleibt nur eine schreibgeschützte Kopie, die nicht mehr für die tägliche Arbeit gedacht ist.',
            whereToGo: 'Wo gehe ich jetzt hin?',
            whereToGoText: 'Folge dem Link auf der Info-Seite zur Zielinstanz und melde dich dort mit deinem bisherigen Konto an. Deine Daten findest du unverändert vor.',
            deleteTitle: 'Lokale Kopie löschen',
            deleteText: 'Administratoren können die schreibgeschützte Kopie auf dieser Instanz endgültig entfernen. Die produktiven Daten auf der Zielinstanz bleiben dabei unverändert.',
        },
        setup: {
            overviewTitle: 'Einrichtungs-Assistent',
            overviewSubtitle: 'So machst du deine Wache startklar.',
            whatIs: 'Was ist das?',
            whatIsText: 'Der Einrichtungs-Assistent führt dich beim ersten Login durch die wichtigsten Einstellungen - Adresse, Module, Berechtigungen, Gruppen - damit du sofort Mitglieder einladen und loslegen kannst.',
            requiredVsOptional: 'Pflicht- und Optional-Schritte',
            requiredVsOptionalText: 'Pflicht-Schritte (Adresse, Module, Mitgliedstypen, Gruppen) müssen vor dem Abschluss erledigt sein. Alle anderen Schritte sind optional und können später nachgeholt werden.',
            dashboardChecklist: 'Checkliste auf der Übersicht',
            dashboardChecklistText: 'Solange Punkte offen sind, zeigt die Übersicht eine Checkliste mit Direktlinks zu den fehlenden Schritten. Nach dem Abschluss bleibt sie versteckt.',
            overviewTip: 'Du kannst den Assistenten jederzeit über das X verlassen - die offenen Punkte erscheinen dann auf der Übersicht.',
            frameTitle: 'So sieht jeder Schritt aus',
            frameText: 'Jeder Schritt hat oben den Namen, rechts daneben die Zählung („Schritt 3 von 12") und darunter einen Fortschrittsbalken. Ganz unten stehen die Schaltflächen: links zurück, rechts speichern und weiter. Optionale Schritte haben zusätzlich „Überspringen".',
            frameHintNote: 'Der graue Satz unter dem Balken zeigt dir kurz, worum es in diesem Schritt geht.',
        },
        setupWelcome: {
            title: 'Schritt: Willkommen',
            subtitle: 'Der Start des Einrichtungs-Assistenten.',
            whatIs: 'Was ist das?',
            whatIsText: 'Das ist die Startseite des Assistenten. Sie erklärt dir in drei Punkten, was gleich auf dich zukommt. Es wird hier noch nichts gespeichert.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Lies die drei Punkte kurz durch.',
            howToStep2: 'Klicke auf „Loslegen". Du kommst dann zum Schritt „Adresse und Standort".',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Eine kurze Begrüßung und eine Liste mit dem, was du gleich einrichtest.',
            leaveTitle: 'Zwischendurch aufhören',
            leaveText: 'Du musst nicht alles auf einmal machen. Wenn du den Assistenten verlässt, zeigt dir die Übersicht eine Liste mit den Punkten, die noch offen sind.',
            tip: 'Nimm dir für den ganzen Assistenten etwa 15 Minuten Zeit. Die Pflicht-Schritte sind schnell erledigt.',
        },
        setupAddress: {
            title: 'Schritt: Adresse und Standort',
            subtitle: 'Wo deine Wache steht.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier trägst du die Adresse deiner Wache ein und setzt einen Punkt auf der Karte. Das ist ein Pflicht-Schritt - ohne ihn kannst du den Assistenten nicht abschließen.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Fülle Straße, Hausnummer, Postleitzahl und Ort aus.',
            howToStep2: 'Setze den Punkt auf der Karte genau auf euer Wachen-Gebäude.',
            howToFind: 'Hat die Instanz eine Adresssuche, setzt „Auf der Karte finden" den Punkt auf die eingetippte Adresse. Trifft die Suche nur die Straße oder den Ort, weist ein Hinweis unter der Karte darauf hin, dass du den Punkt noch auf das Gebäude ziehen musst. Gespeichert wird erst mit dem Speichern-Knopf.',
            howToStep3: 'Klicke auf „Speichern und weiter". Fehlt noch etwas, erscheint ein roter Hinweis.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Ein Formular für die Adresse und darunter eine Karte, auf die du klickst.',
            whyTitle: 'Warum ist das wichtig?',
            whyText: 'Der Punkt auf der Karte wird für die Suche nach Wachen in der Nähe gebraucht. Ohne ihn finden dich andere Wachen nicht, und die Entfernungs-Suche bleibt leer.',
            tip: 'Klicke auf der Karte lieber einmal zu genau als zu ungenau - du kannst den Punkt jederzeit wieder verschieben.',
        },
        setupModules: {
            title: 'Schritt: Module aktivieren',
            subtitle: 'Welche Bereiche deine Wache nutzt.',
            whatIs: 'Was ist das?',
            whatIsText: 'Ember besteht aus Bereichen wie Inventar, Termine oder Wiki. Hier schaltest du an, was ihr wirklich braucht. Ausgeschaltete Bereiche verschwinden komplett aus der Seitenleiste.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Schiebe den Schalter neben einem Bereich nach rechts, um ihn anzuschalten.',
            howToStep2: 'Klicke auf „Speichern und weiter". Deine Auswahl gilt sofort für alle Mitglieder.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Eine Liste mit einem Schalter pro Bereich und einer Zeile dazu, wofür er da ist. Grün heißt an, rot heißt aus.',
            laterTitle: 'Später ändern',
            laterText: 'Du kannst Bereiche jederzeit wieder an- und ausschalten. Nichts geht dabei verloren: Schaltest du einen Bereich wieder an, sind alle alten Daten noch da.',
            tip: 'Fang mit wenigen Bereichen an. Zu viele Menüpunkte am ersten Tag verwirren deine Mitglieder mehr, als sie helfen.',
        },
        setupMemberTypes: {
            title: 'Schritt: Rechte je Mitgliedstyp',
            subtitle: 'Wer darf was, je nach Art des Mitglieds.',
            whatIs: 'Was ist das?',
            whatIsText: 'Jedes Mitglied hat einen Typ: Probe, Mitglied, Erziehungsberechtigter, Team oder Leitung. Hier legst du fest, welche Rechte jeder Typ automatisch bekommt. Das ist ein Pflicht-Schritt.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Klicke links auf einen Mitgliedstyp.',
            howToStep2: 'Setze rechts die Haken bei den Rechten, die dieser Typ haben soll.',
            howToStep3: 'Deine Änderung wird sofort gespeichert. Klicke danach auf „Speichern und weiter".',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Links die Liste der Typen, rechts die Rechte des gerade gewählten Typs.',
            lockedTitle: 'Graue Haken',
            lockedText: 'Manche Rechte gehören fest zu einem Typ und lassen sich nicht abwählen - eine Leitung ist zum Beispiel immer Verwalterin. Diese Haken sind grau und nicht anklickbar.',
            tip: 'Schau dir vor allem die Leitung genau an. Wer hier Rechte bekommt, kann die ganze Wache umstellen.',
        },
        setupGroups: {
            title: 'Schritt: Mitgliedergruppen',
            subtitle: 'Mitglieder bündeln, die zusammengehören.',
            whatIs: 'Was ist das?',
            whatIsText: 'Gruppen fassen Mitglieder zusammen, die ähnliche Aufgaben haben - zum Beispiel eine Jugendgruppe oder ein Fachbereich. Über Gruppen vergibst du Rechte und schränkst Termine oder Neuigkeiten ein, ohne jedes Mitglied einzeln anzufassen.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Tippe links unten einen Gruppennamen ein und klicke auf Hinzufügen.',
            howToStep2: 'Wähle die Gruppe aus und gib ihr rechts eine Farbe und ihre Rechte.',
            howToStep3: 'Mit den Pfeilen schiebst du Gruppen nach oben oder unten.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Links die Gruppenliste mit Pfeilen und Löschen, rechts Farbe und Rechte der gewählten Gruppe.',
            orderTitle: 'Farbe und Reihenfolge',
            orderText: 'Die Farbe erscheint als kleiner Punkt neben dem Namen des Mitglieds. Gehört jemand zu mehreren Gruppen, gewinnt die oberste Gruppe der Liste.',
            tip: 'Zwei oder drei Gruppen reichen für den Anfang völlig. Du kannst jederzeit weitere anlegen.',
        },
        setupMail: {
            title: 'Schritt: E-Mail-Versand der Wache',
            subtitle: 'Ein eigener Absender für eure Benachrichtigungen.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier kannst du einen eigenen E-Mail-Versand für deine Wache hinterlegen. Der Schritt ist freiwillig - du darfst ihn ohne schlechtes Gewissen überspringen.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Wähle oben einen Anbieter aus. Bleibt „NONE" stehen, wird nichts eingerichtet.',
            howToStep2: 'Trage Absenderadresse und Absendername ein - das sieht der Empfänger.',
            howToStep3: 'Fülle die Felder aus, die dein Anbieter verlangt, und klicke auf „Speichern und weiter".',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Eine Auswahl für den Anbieter und darunter die passenden Felder. Bei jedem Anbieter sehen sie etwas anders aus.',
            withoutTitle: 'Ohne Einrichtung geht auch alles',
            withoutText: 'Einladungen, Passwort-Mails und Bestätigungen verschickt das System immer selbst. Ein eigener Versand lohnt sich erst, wenn ihr sehr viele Erinnerungen und Berichte verschickt.',
            tip: 'Die Zugangsdaten deines Anbieters bekommst du von dort, wo ihr euren E-Mail-Dienst gebucht habt. Frag im Zweifel die Person, die eure Homepage betreut.',
        },
        setupBranding: {
            title: 'Schritt: Erscheinungsbild',
            subtitle: 'Logo und Farben deiner Wache.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier gibst du Ember das Aussehen deiner Wache: ein Logo, eine Grundeinstellung für hell oder dunkel und wahlweise eigene Farben. Dieser Schritt ist freiwillig.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Wähle oben, ob deine Mitglieder Aussehen und Gefühl selbst ändern dürfen.',
            howToStep2: 'Schalte eigene Farben an, wenn ihr Vereinsfarben nutzen wollt, und stelle sie ein.',
            howToStep3: 'Lade unten ein Logo hoch. Es darf höchstens 2 MB groß sein.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Drei Blöcke untereinander: Grundeinstellung, eigene Farben und Logo.',
            lockTitle: 'Mitglieder festlegen lassen oder nicht',
            lockText: 'Lässt du die Schalter offen, darf jedes Mitglied sein eigenes Aussehen wählen. Sperrst du sie, sehen alle genau das, was du hier einstellst.',
            tip: 'Ein Logo mit durchsichtigem Hintergrund sieht in der hellen und in der dunklen Ansicht gut aus.',
        },
        setupFirstEvent: {
            title: 'Schritt: Erster Termin',
            subtitle: 'Ein Beispiel-Termin für deine Mitglieder.',
            whatIs: 'Was ist das?',
            whatIsText: 'Ein leerer Terminkalender wirkt schnell verlassen. Hier kannst du direkt einen ersten Termin anlegen - zum Beispiel den nächsten Übungsabend. Der Schritt ist freiwillig.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Klicke auf „Termin-Editor öffnen". Du landest im normalen Termin-Formular.',
            howToStep2: 'Fülle den Termin aus und speichere ihn.',
            howToStep3: 'Danach kommst du automatisch wieder in den Assistenten zurück.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Ein kurzer Hinweiskasten, eine große Schaltfläche und daneben ein kleiner Link zum Überspringen.',
            moduleTitle: 'Nur wenn Termine an sind',
            moduleText: 'Dieser Schritt taucht nur auf, wenn du im Schritt „Module" den Bereich Termine angeschaltet hast.',
            tip: 'Der Termin-Editor kann alles: Wiederholungen, Anmeldungen, Kategorien. Für den Anfang reichen Name, Datum und Uhrzeit.',
        },
        setupKbSeed: {
            title: 'Schritt: Wiki starten',
            subtitle: 'Die erste Seite im Wiki deiner Wache.',
            whatIs: 'Was ist das?',
            whatIsText: 'Das Wiki ist die Sammelstelle für alles zum Nachlesen. Hier legst du eine erste Seite an, damit es nicht leer bleibt. Der Schritt ist freiwillig.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Gib der Seite einen Namen, zum Beispiel „Über uns". Ohne Namen geht es nicht weiter.',
            howToStep2: 'Schreib eine kurze Beschreibung - die ist freiwillig.',
            howToStep3: 'Schreib den Inhalt in den Editor und klicke auf „Seite anlegen".',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Ein Feld für den Namen, ein Feld für die Beschreibung und darunter der Editor für den Text.',
            editorTitle: 'Der Editor',
            editorText: 'Im Editor schreibst du ganz normalen Text. Über die Leiste darüber machst du Wörter fett, baust Listen oder fügst Überschriften ein.',
            tip: 'Fang mit einer Kontaktseite an. Das ist die Seite, nach der neue Mitglieder als Erstes suchen.',
        },
        setupFederation: {
            title: 'Schritt: Sichtbarkeit im Verzeichnis',
            subtitle: 'Ob andere Wachen dich finden dürfen.',
            whatIs: 'Was ist das?',
            whatIsText: 'Wachen können sich gegenseitig finden und Inhalte teilen. Hier entscheidest du, wo deine Wache im Verzeichnis auftaucht: öffentlich auf /discovery und bei anderen Ember-Instanzen, nur für Angemeldete dieser Instanz oder gar nicht. Der Schritt zeigt dir genau, welche Angaben eine öffentliche Listung weitergibt. Der Schritt ist freiwillig.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Wähle „Öffentlich gelistet", „Nur auf dieser Instanz" oder „Versteckt". Unter jeder Wahl steht, was sie bedeutet.',
            howToStep2: 'Lies, welche Angaben eine öffentliche Listung zeigt, und schreib eine kurze Beschreibung, die andere im Verzeichnis sehen.',
            howToStep3: 'Entscheide mit dem Schalter, ob dein öffentliches Wiki mit verlinkt wird, und speichere. Du kannst auch mit der Voreinstellung speichern; der Schritt gilt dann als erledigt.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Eine Auswahl für die Sichtbarkeit mit Erklärungen, die Liste der Angaben einer öffentlichen Listung, ein Textfeld für die Beschreibung und ein Schalter für das Wiki.',
            defaultTitle: 'Voreinstellung',
            defaultText: 'Neue Wachen stehen zunächst auf „Öffentlich gelistet". Andere Ember-Instanzen holen die Angaben dann regelmäßig ab und zeigen eure Wache auf ihren Discovery-Seiten. Möchtest du das nicht, stelle hier um; später geht das jederzeit unter Föderation → Einstellungen.',
            tip: 'Versteckt heißt wirklich versteckt: Andere Wachen können dich dann nicht suchen und dir auch keine Partnerschaft anbieten.',
        },
        setupInvites: {
            title: 'Schritt: Mitglieder einladen',
            subtitle: 'Die ersten Zugänge für dein Team.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier legst du deine Mitglieder an. Jedes Mitglied bekommt eine E-Mail und setzt sich damit selbst ein Passwort. Der Schritt ist freiwillig.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Wähle oben eine der drei Möglichkeiten aus.',
            howToStep2: 'Trage die Mitglieder ein und wähle Mitgliedstyp und Gruppe.',
            howToStep3: 'Klicke auf „Speichern und weiter". Die Einladungen gehen sofort raus.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Oben drei Umschalter, darunter das Formular der gewählten Möglichkeit.',
            tabsTitle: 'Die drei Möglichkeiten',
            tabsRich: 'Detail-Formular: eine Zeile pro Person mit Vorname, Nachname und E-Mail. Bei Mitgliedern kannst du zusätzlich Erziehungsberechtigte eintragen.',
            tabsBulk: 'Schnell-Liste: du wirfst einfach viele E-Mail-Adressen hinein, alle bekommen denselben Mitgliedstyp und dieselbe Gruppe.',
            tabsCsv: 'Tabellen-Import: für große Listen aus einer Tabelle. Eine Schaltfläche bringt dich zur Import-Seite und danach wieder hierher zurück.',
            tip: 'Lade zuerst nur zwei, drei Personen ein und probiere den Ablauf einmal komplett durch. Danach kommt der Rest.',
        },
        setupFinish: {
            title: 'Schritt: Fertig',
            subtitle: 'Der Abschluss der Einrichtung.',
            whatIs: 'Was ist das?',
            whatIsText: 'Das ist der letzte Schritt. Hier schließt du die Einrichtung ab, und die Checkliste auf der Übersicht verschwindet.',
            howTo: 'Wie benutze ich das?',
            howToStep1: 'Klicke auf „Erste Schritte beginnen", wenn du dir Ember zeigen lassen willst.',
            howToStep2: 'Oder klicke auf „Zur Übersicht", um sofort loszulegen.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Ein kurzer Glückwunsch und zwei Schaltflächen in der Mitte.',
            missingTitle: 'Wenn noch etwas fehlt',
            missingText: 'Sind Pflicht-Schritte offen, erscheint ein roter Hinweis und der Assistent bringt dich zum ersten fehlenden Schritt zurück. Ist der E-Mail-Versand nicht eingerichtet, siehst du dazu nur einen blauen Hinweis - abschließen kannst du trotzdem.',
            tip: 'Der erste Schritt ist ein kurzer Rundgang durch die Bereiche deiner Wache. Du kannst ihn jederzeit unterbrechen und später auf der Startseite fortsetzen.',
        },
        scanShared: {
            title: 'Barcode scannen',
            intro: 'Neben jedem Feld für die interne ID findest du eine Scan-Schaltfläche. Sie öffnet die Kamera deines Geräts und liest gedruckte Barcodes (Code 128, Code 39, QR, Data Matrix, EAN, UPC) automatisch ein. Der erkannte Wert wird direkt ins Feld geschrieben.',
            tipPermission: 'Beim ersten Klick fragt der Browser einmal um Kamerafreigabe - verweigerst du sie, kannst du sie später in den Browser-Einstellungen wieder erlauben. Tippen funktioniert weiterhin überall.',
            tipDistance: 'Halte das Handy ungefähr 10 cm über das Etikett. Wenn das Bild verschwommen ist, gib der Kamera einen Moment zum Fokussieren.',
            tipNarrow: 'Wirken Code-128-Etiketten (vor allem Variante C) zu schmal, ziehe das Handy etwas näher heran oder zoome in der Vorschau, damit die schmalen Balken sauber erkannt werden.',
            tipHttps: 'Die Kamera funktioniert nur über eine sichere Verbindung (HTTPS) oder lokal. In der Produktivumgebung ist das schon eingerichtet.',
            tipNormalisation: 'Eingaben werden automatisch getrimmt und in Großbuchstaben umgewandelt - egal ob du tippst oder scannst, der Treffer ist derselbe.',
            continuousTitle: 'Schnellprüfung: Mehrfach scannen',
            continuousText: 'In der Schnellprüfung bleibt das Scan-Fenster offen. Jeder erkannte Gegenstand wird kurz mit „Erkannt" bestätigt, und du kannst direkt den nächsten halten. Schließe das Fenster, wenn du fertig bist.',
        },
        roles: {
            member: 'Mitglied',
            memberManager: 'Erziehungsberechtigter',
            team: 'Team',
            manager: 'Verwalter',
        },
        permissionLabel: {
            eventEdit: 'Nur für alle, die Termine bearbeiten dürfen',
            eventManage: 'Nur für alle, die Termine verwalten dürfen',
            eventRegistration: 'Nur für die Verwaltung von Anmeldungen',
            waitlistRead: 'Nur für alle, die Wartelisten lesen dürfen',
            knowledgeEdit: 'Nur für Wiki-Bearbeiter',
            memberEdit: 'Nur für Mitgliederbearbeiter',
            newsEdit: 'Nur für Neuigkeiten-Bearbeiter',
            newsManager: 'Nur für Neuigkeiten-Verwalter',
            boardManager: 'Nur für Board-Verwalter',
            procedureEdit: 'Nur für Ablauf-Bearbeiter',
            procedureManager: 'Nur für Ablauf-Verwalter',
            memberExport: 'Nur mit Exportberechtigung',
            inventoryCreate: 'Nur mit Inventar-Erstellungsrecht',
            inventoryEdit: 'Nur mit Inventar-Bearbeitungsrecht',
            inventoryManage: 'Nur für Inventarverwalter',
            inventoryLending: 'Nur für Ausleih-Verwalter',
            lostAndFoundCreate: 'Nur mit Fundbüro-Erstellungsrecht',
            lostAndFoundManage: 'Nur für Fundbüro-Verwalter',
            checklistManage: 'Nur für Checklisten-Verwalter',
            testConfigure: 'Nur für Test-Konfiguratoren',
            protocolConfigure: 'Nur für Protokoll-Bearbeiter',
            protocolShare: 'Nur mit dem Recht, Protokolle zu teilen',
            catalogShare: 'Nur mit dem Recht, Testkataloge zu teilen',
            protocolCreate: 'Nur für Prüfungs-Ersteller',
            protocolManager: 'Nur für Protokoll-Verwalter',
            pageEdit: 'Nur für Seiten-Bearbeiter',
            pageManager: 'Nur für Seiten-Verwalter',
            stationAdministrator: 'Nur für die Administration der Wache',
            documentEditMember: 'Nur für Verwalter von Mitgliederdokumenten',
        },
        welcome: {
            title: 'Willkommen im Hilfe-Center',
            subtitle: 'Hier findest du Anleitungen und Erklärungen zu allen Funktionen von Ember.',
            whatIs: 'Was ist das Hilfe-Center?',
            whatIsText: 'Das Hilfe-Center erklärt dir, wie Ember funktioniert. Egal ob du gerade erst angefangen hast oder schon länger dabei bist - hier findest du Antworten.',
            whatIsText2: 'Jede Seite im Hilfe-Center erklärt einen Bereich von Ember. Du siehst Beispiele, wie die Seiten aussehen, und bekommst Tipps zur Bedienung.',
            howToUse: 'Wie benutze ich das Hilfe-Center?',
            howToUseText: 'Links in der Seitenleiste findest du alle Themen. Klicke einfach auf ein Thema, um mehr darüber zu erfahren.',
            howToUseText2: 'Auf vielen Hilfe-Seiten kannst du zwischen verschiedenen Rollen wechseln (z.B. Mitglied, Team, Verwalter), um zu sehen, was für dich relevant ist.',
            basicsTitle: 'Grundlagen',
            basicsText: 'Bevor du dich durch die einzelnen Bereiche klickst, schau dir am besten die Grundlagen an:',
            section: {
                overview: {
                    title: 'Was ist Ember?',
                    desc: 'Überblick über das Produkt und seine Funktionen',
                },
                videos: {
                    title: 'Erklärvideos',
                    desc: 'Kurze Videos, die durch die Bereiche führen',
                },
                permissions: {
                    title: 'Berechtigungen & Nutzertypen',
                    desc: 'Wer darf was? Das Berechtigungssystem erklärt',
                },
                modules: {
                    title: 'Module & Navigation',
                    desc: 'Welche Bereiche gibt es und wie schaltet man sie an/aus',
                },
                hosting: {
                    title: 'Selbst betreiben',
                    desc: 'Technische Infos zum Hosten einer eigenen Instanz',
                },
                federation: {
                    title: 'Föderation',
                    desc: 'Was geteilte Inhalte von anderen Feuerwehren bedeuten',
                },
            },
            otherPages: 'Weitere Hilfe-Seiten',
            shortcutsTitle: 'Mit der Tastatur schneller',
            shortcutsConfirm: 'In jedem Dialog liegt der Fokus schon auf dem bestätigenden Knopf, die Eingabetaste '
                + 'löst ihn also direkt aus. Bist du in einem Textfeld, wo die Eingabetaste dem Feld gehört, '
                + 'bestätigt Umschalt zusammen mit der Eingabetaste.',
            shortcutsSkip: 'Hältst du beim Klick auf Löschen oder eine andere Rückfrage die Umschalttaste, wird die '
                + 'Frage übersprungen und die Aktion sofort ausgeführt. Praktisch, wenn du mehrere Einträge '
                + 'nacheinander wegräumst.',
            shortcutsSkipSafety: 'Ausgenommen sind die Sicherheitsstopps, die immer fragen: dein eigenes Konto löschen, '
                + 'der letzte Schritt beim Löschen eines Mitglieds, ein Einmalpasswort ersetzen, eine Wache '
                + 'importieren, Signaturschlüssel wiederherstellen und die Frage beim Verlassen ungespeicherter '
                + 'Änderungen.',
            shortcutsSkipInput: 'Ebenso fragen Dialoge immer, in denen du einen Grund, eine Notiz oder eine Auswahl angibst.',
            otherPagesText: 'Neben den Grundlagen gibt es detaillierte Hilfe-Seiten zu jedem Bereich der Anwendung:',
            goToStation: 'Wachen-Hilfe',
            goToAdmin: 'Admin-Hilfe',
            tip: 'Du kannst das Hilfe-Center jederzeit über das Ember-Logo oben rechts in der Leiste '
                + 'erreichen. Es geht in einem neuen Tab auf, deine Arbeit bleibt also stehen.',
        },
        basics: {
            sidebar: 'Grundlagen',
            sidebarOverview: 'Was ist Ember?',
            sidebarVideos: 'Erklärvideos',
            sidebarPermissions: 'Berechtigungen & Nutzertypen',
            sidebarModules: 'Module & Navigation',
            sidebarHosting: 'Selbst betreiben',
            sidebarHostingConfiguration: 'Konfiguration',
            sidebarFederation: 'Föderation',
            sidebarSeals: 'Dokumente prüfen',
            sidebarSignature: 'Deine Unterschrift',
            signature: {
                title: 'Deine Unterschrift',
                subtitle: 'So legst du deine Unterschrift für Dokumente an.',
                whatIs: 'Wofür ist die Unterschrift?',
                whatIsText: 'Wenn du in Ember ein Dokument unterschreibst, kommt ein Bild deiner Unterschrift in dein Feld. So zeigt auch ein ausgedrucktes Dokument, wer unterschrieben hat.',
                whatIsText2: 'Die Unterschrift gehört zu deinem Konto und gilt an jeder Wache. Niemand sonst kann sie in ein Dokument setzen.',
                howTo: 'Wie lege ich sie an?',
                step1: 'Öffne die Einstellungen deines Kontos und dort den Bereich Unterschrift.',
                step2: 'Zeichne im weißen Feld mit dem Finger, einem Stift oder der Maus. Oder wähle Name tippen, dann setzt Ember deinen Namen in eine Schreibschrift.',
                step3: 'Klicke auf Unterschrift speichern. Du kannst auch ein Foto deiner Unterschrift auf Papier hochladen. Ember schneidet sie aus und macht den Hintergrund durchsichtig.',
                exampleTitle: 'So sieht das aus',
                consentTitle: 'Briefe automatisch unterschreiben',
                consentText: 'Manche Briefe stellst du für die Wache aus, zum Beispiel Urkunden. Schaltest du den Schalter ein, setzt Ember deine Unterschrift in diese Briefe, sobald jemand sie erstellt. Danach versiegelt Ember den Brief für die Wache.',
                consentText2: 'Das gilt nur für Vorlagen, die dich selbst als ausstellende Person nennen. Ohne Zustimmung oder ohne gespeicherte Unterschrift bleibt das Feld leer und der Brief unversiegelt.',
                withoutTitle: 'Ohne gespeicherte Unterschrift',
                withoutText: 'Du musst keine Unterschrift speichern. Dann fragt Ember dich beim Unterschreiben jedes Mal nach einer, und du kannst sie dort auch für das nächste Mal speichern.',
                tip: 'Löschst du deine Unterschrift, bleibt sie in Dokumenten, die du schon unterschrieben hast. Neue Dokumente bekommen dann eine neue Unterschrift.',
            },
            sidebarMessages: 'Sicherheit bei Nachrichten',
            messages: {
                title: 'Sicherheit bei Nachrichten',
                subtitle: 'Wer dir schreiben kann, was Erziehungsberechtigte festlegen und was mit deinen Nachrichten passiert.',
                whoTitle: 'Wer kann mir schreiben?',
                whoText: 'Dir schreiben können nur Leute, die mit dir in mindestens einer Wache sind. Dort kennt man sich meistens.',
                whoStays: 'Gibt es eine Unterhaltung schon, bleibt sie, auch wenn ihr später keine gemeinsame Wache mehr habt.',
                whoPartners: 'Leute aus Partnerwachen können dir nicht schreiben, denn sie haben hier kein Konto.',
                whoNames: 'In Nachrichten steht immer der Name aus deinem Konto, kein Spitzname aus einer Wache.',
                guardianTitle: 'Kinder mit Erziehungsberechtigten',
                guardianText: 'Hat jemand in einer Wache Erziehungsberechtigte, sind Nachrichten zuerst aus. Erst wenn eine erziehungsberechtigte Person sie erlaubt, kann das Kind schreiben und angeschrieben werden. Schaltet sie es wieder ab, verschwinden die Unterhaltungen, gelöscht wird aber nichts. Ist keine erziehungsberechtigte Person mehr eingetragen, gilt dasselbe wie für alle anderen.',
                blockTitle: 'Blockieren',
                blockText: 'Blockierst du jemanden, kann die Person keine direkte Unterhaltung mit dir mehr starten und dich in keine Gruppe holen. In gemeinsamen Gruppen sind ihre Nachrichten eingeklappt, und ihre Reaktionen siehst du nicht. Die Person erfährt davon nichts.',
                reportTitle: 'Melden',
                reportText: 'Direkte Unterhaltungen und Gruppen gehören den Leuten, die darin schreiben, und keiner Wache. Dort kann man nichts melden. Wenn dich jemand bedrängt, blockiere die Person und sprich mit jemandem, dem du vertraust.',
                reportStationText: 'Wachenchats gehören dagegen der Wache. Dort kannst du eine Nachricht melden. Die Meldung geht an die, die die Chats moderieren. Sie sehen die Nachricht mit dem, was davor und danach geschrieben wurde, und können sie für die Wache entfernen.',
                stationTitle: 'Wachenchats',
                stationText: 'Eine Wache kann Chats für alle eröffnen oder für die, die sie auswählt, etwa eine Gruppe zusammen mit ihrer Leitung. Wer dazugehört, ist automatisch dabei, und wer geht, ist draußen. Verlassen kannst du so einen Chat nicht, aber stummschalten. Kinder sind erst dabei, wenn eine erziehungsberechtigte Person Nachrichten erlaubt hat. Die Wache kann auch die Erziehungsberechtigten dazuholen.',
                storedTitle: 'Wo liegen meine Nachrichten?',
                storedText: 'Nachrichten sind nicht Ende-zu-Ende-verschlüsselt. Das heißt: Sie liegen lesbar auf dem Server dieser Ember-Installation, so wie alles andere in Ember auch. Schreib keine Passwörter oder Geheimnisse hinein.',
                deletedText: 'Löschst du dein Konto, bleiben deine Nachrichten für die anderen stehen, mit „Gelöschtes Konto" als Absender. Eine Unterhaltung, in der niemand mehr ist, wird ganz gelöscht, ein Wachenchat bleibt bei der Wache. Im Datenexport deines Kontos stehen deine eigenen Nachrichten, nicht die der anderen.',
                tip: 'Du entscheidest selbst, wem du antwortest. Kennst du jemanden nicht, musst du nicht zurückschreiben.',
            },
            sidebarAccountLinks: 'Konto mit einer Wache verknüpfen',
            accountLinks: {
                title: 'Konto mit einer Wache verknüpfen',
                subtitle: 'Warum eine Wache dich fragt, bevor sie dein Konto bekommt.',
                whatIs: 'Worum geht es?',
                whatIsText: 'Dein Konto gehört dir. Eine Wache kann deine Adresse einladen oder bei einem Umzug mitbringen. Gibt es zu der Adresse schon ein Konto, fragt Ember dich zuerst. Bis du zustimmst, kann die Wache dein Konto nicht erreichen.',
                askedTitle: 'Wann wirst du gefragt?',
                askedText: 'Nach deiner nächsten Anmeldung erscheint ein Fenster mit der Anfrage. Kann deine Installation Mails versenden, bekommst du zusätzlich eine Mail mit einem Link. Der Link öffnet die Anfrage nur, wenn du mit diesem Konto angemeldet bist. Zugestimmt ist damit noch nichts.',
                howTo: 'Wie antworte ich?',
                step1: 'Lies, welche Wache fragt und für welches Mitglied.',
                step2: 'Klicke auf Zustimmen, wenn du dazugehören möchtest. Die Wache bekommt dann Bescheid.',
                step3: 'Klicke auf Ablehnen, wenn du die Wache nicht kennst. Das Mitglied bleibt dann ohne Konto.',
                step4: 'Mit Später schließt du das Fenster. Die Anfrage findest du unter Konto bei Verknüpfungen. Nach 30 Tagen ohne Antwort verfällt sie.',
                exampleTitle: 'So sieht eine Anfrage aus',
                exampleStation: 'Jugendfeuerwehr Musterstadt',
                exampleMember: 'Lena Weber',
                exampleInviter: 'Jonas Becker',
                stationTitle: 'Was sieht die Wache?',
                stationText: 'Beim Mitglied steht, ob die Anfrage wartet, abgelehnt wurde oder abgelaufen ist. Solange sie wartet, fehlen dort alle Aktionen für das Konto.',
                associationTitle: 'Anfragen von Verbänden',
                associationText: 'Auch ein Verband fragt zuerst, wenn er eine Adresse aufnimmt, zu der es schon ein Konto gibt. Die Anfrage nennt den Verband und die Rolle, die er dir anbietet. Erst wenn du zustimmst, gehörst du mit dieser Rolle zum Verband. Lehnst du ab, entsteht nichts. Bis dahin erreicht der Verband dein Konto nicht.',
                exampleAssociation: 'Kreisverband Musterland',
                sharedTitle: 'Konten, die mehreren gehören',
                sharedText: 'Gehört dein Konto mehreren Wachen oder einem Verband, darf keine Wache deine Adresse oder deine Anmeldung ändern. Das machst nur du selbst. Hat ein Umzug ein Konto für dich angelegt, gilt das auch, bis du es über den Link in deiner Mail eingerichtet hast. Kann dich keine Mail erreichen, weil deine Installation keine Mails versendet oder weder du noch eine erziehungsberechtigte Person eine Adresse hat, reicht es, dich mit dem mitgebrachten Passwort anzumelden und es durch ein neues zu ersetzen.',
                findableTitle: 'Über den Namen gefunden werden',
                findableText: 'Wer mit dir eine Wache oder einen Verband teilt, kann dich über deinen Namen finden und fragen. Mit „Für alle Wachen auffindbar“ kann das jede Wache dieser Instanz. Deine Adresse sieht dabei niemand. Aufgenommen wirst du erst, wenn du zustimmst. Nach einer Absage fragt dich die Wache 30 Tage lang nicht erneut.',
                tip: 'Kennst du die Wache nicht, lehne die Anfrage ab. Niemand bekommt dadurch Zugriff auf dein Konto.',
            },
            seals: {
                title: 'Dokumente prüfen',
                subtitle: 'So prüfst du, ob ein versiegeltes Dokument echt und unverändert ist.',
                whatIs: 'Was ist ein Siegel?',
                whatIsText: 'Manche Dokumente versiegelt deine Wache in Ember. Das Siegel ist eine einfache elektronische Signatur der Wache. Es zeigt, welche Wache das Dokument ausgestellt hat und dass seitdem niemand etwas daran geändert hat.',
                whatIsText2: 'Ein Siegel ist keine Unterschrift einer Person. Es belegt auch nicht, ob der Inhalt stimmt.',
                howTo: 'Wie prüfe ich ein Dokument?',
                step1: 'Öffne die Seite Dokument prüfen. Du erreichst sie über den Link hier oder über Dokument prüfen unten auf den öffentlichen Seiten einer Wache. Ein Konto brauchst du nicht.',
                openPage: 'Zur Seite Dokument prüfen',
                step2: 'Ziehe das PDF in das Feld oder klicke auf PDF auswählen. Die Datei darf höchstens 25 MB groß sein.',
                step3: 'Ember prüft die Datei sofort und zeigt dir das Ergebnis. Gespeichert wird die Datei dabei nicht.',
                resultsTitle: 'Was bedeuten die Ergebnisse?',
                resultSealedHere: 'Grün: Eine Wache dieser Installation hat das Dokument versiegelt, und es ist unverändert.',
                resultAltered: 'Rot mit Kreuz: Der versiegelte Inhalt wurde verändert oder die Datei ist beschädigt. Verlass dich nicht auf sie.',
                resultModifiedAfterSealing: 'Rot mit Warnzeichen: Der versiegelte Inhalt ist unverändert, aber die Datei wurde danach geändert. Was sie zeigt, ist nicht genau das, was versiegelt wurde.',
                resultNotIssuedHere: 'Blau: Das Siegel stammt nicht von dieser Installation. Die Seite kann es deshalb nicht prüfen.',
                resultInvalid: 'Rot mit Sperrzeichen: Das Siegel ist ungültig, etwa weil sein Zertifikat gesperrt oder abgelaufen ist.',
                resultUnclear: 'Grau: Das Siegel ließ sich nicht sicher prüfen. In den Einzelheiten steht, warum.',
                resultNone: 'Trägt das PDF gar kein Siegel, steht das auch dort.',
                exampleTitle: 'So sieht das aus',
                revokedTitle: 'Gesperrter Schlüssel',
                revokedText: 'Manchmal sperrt eine Wache ihren Schlüssel später. Hat ein Zeitstempel das Siegel vor der Sperre bestätigt, bleibt es gültig. Die Seite zeigt dir dann, dass der Schlüssel erst später gesperrt wurde und das Siegel von davor stammt.',
                heldTitle: 'Liegt die Datei bei Ember?',
                heldText: 'Unter dem Ergebnis steht, ob diese Installation genau diese Datei aufbewahrt. Wenn nicht, ist das kein schlechtes Zeichen. Eine Kopie kann auch woanders liegen.',
                evidenceTitle: 'Wer hat unterschrieben?',
                evidenceText: 'Bei einem unterschriebenen Dokument zeigt die Seite außerdem, wer welches Feld wann und womit unterschrieben hat, und ob mehrere Felder in einem Schritt bestätigt wurden. Diese Angaben trägt die Datei unsichtbar bei sich. Ob sie unverändert sind, zeigt die Prüfung des Siegels. Den ausführlichen Nachweis zum Ausdrucken lädst du in Ember neben dem Dokument herunter.',
                compareTitle: 'Selbst nachprüfen',
                compareText: 'Klappe die Einzelheiten auf. Dort steht der SHA-256-Fingerabdruck unter Ausgestellt von. Vergleiche ihn mit dem Fingerabdruck unten auf den öffentlichen Seiten der Wache. Stimmen beide überein, stammt das Siegel von dieser Installation.',
                compareText2: 'Ein Fingerabdruck ist eine lange Folge aus Zahlen und Buchstaben. Jede Zertifizierungsstelle hat ihren eigenen.',
                offlineTitle: 'Ohne Ember prüfen',
                offlineText: 'Das Siegel steckt im PDF selbst. Deshalb lässt es sich auch in einem PDF-Programm wie dem Adobe Acrobat Reader prüfen, ohne Internet und auch dann, wenn es die Wache in Ember nicht mehr gibt.',
                offlineStep1: 'Lade auf den öffentlichen Seiten der Wache unten das Zertifikat herunter. Prüfe, dass sein Fingerabdruck mit dem auf der Seite übereinstimmt.',
                offlineStep2: 'Füge das Zertifikat in deinem PDF-Programm als vertrauenswürdig hinzu. Im Acrobat Reader geht das unter Einstellungen, Unterschriften, Identitäten und vertrauenswürdige Zertifikate.',
                offlineStep3: 'Öffne das Dokument. Das Programm zeigt in der Leiste der Unterschriften, ob das Siegel gültig ist und ob das Dokument seitdem geändert wurde.',
                offlineText2: 'Ohne diesen Schritt meldet das Programm, dass es die Identität nicht kennt. Das heißt nur, dass es der Wache noch nicht vertraut. Eine Änderung am Dokument zeigt diese Meldung nicht an.',
                limitsTitle: 'Was beweist ein unterschriebenes Dokument nicht?',
                limitsText: 'Eine Unterschrift in Ember ist eine einfache elektronische Unterschrift. Sie zeigt, welches Konto unterschrieben hat und dass das Dokument danach unverändert blieb. Wer gerade am Gerät saß, kann sie nicht beweisen.',
                limitsText2: 'Verlangt ein Gesetz die Schriftform, ersetzt sie die Unterschrift auf Papier nicht. Für solche Dokumente braucht es weiter ein unterschriebenes Blatt Papier.',
                tip: 'Bekommst du ein versiegeltes Dokument per Mail, prüfe es am besten gleich. So weißt du sicher, dass es unterwegs niemand verändert hat.',
            },
            videos: {
                title: 'Erklärvideos',
                subtitle: 'Ember in kurzen Videos, eines pro Thema.',
                whatIs: 'Was liegt hier?',
                whatIsText: 'Eine Reihe kurzer Videos, die durch Ember führen: von der Einladung und dem ersten '
                    + 'Anmelden über Termine und dein Profil bis zu den Bereichen, die das Team und die Leitung '
                    + 'brauchen. Jedes ist für sich verständlich, du musst also nicht bei eins anfangen.',
                watch: 'Ansehen',
                openOnYoutube: 'Playlist bei YouTube öffnen',
                tip: 'Die Videos laufen über die cookiefreie Adresse von YouTube. Etwas auf deinem Gerät '
                    + 'gespeichert wird erst, wenn du ein Video wirklich abspielst.',
            },
            overview: {
                title: 'Was ist Ember?',
                subtitle: 'Ein Überblick über das Produkt, seine Ziele und Funktionen.',
                whatIs: 'Wofür ist Ember da?',
                whatIsText: 'Ember ist eine Web-Anwendung zur Verwaltung von Jugendfeuerwehren und ähnlichen Jugendgruppen. Es hilft dir, Mitglieder, Anwesenheit, Ausrüstung, Termine und vieles mehr digital zu organisieren.',
                whatIsText2: 'Statt Papierlisten, Excel-Tabellen und verstreuter Kommunikation bietet Ember alles an einem Ort - zugänglich über den Browser auf Handy, Tablet oder Computer.',
                whoFor: 'Für wen ist Ember?',
                whoForText: 'Ember wurde hauptsächlich für Jugendfeuerwehren entwickelt, eignet sich aber für alle Gruppen, die:',
                whoFor1: 'Mitglieder und deren Daten verwalten müssen',
                whoFor2: 'Regelmäßige Übungstermine haben und Anwesenheit erfassen wollen',
                whoFor3: 'Ausrüstung an Mitglieder ausgeben und verfolgen',
                whoFor4: 'Termine, Neuigkeiten und Umfragen organisieren',
                features: 'Was kann Ember alles?',
                featuresText: 'Ember besteht aus verschiedenen Modulen, die du einzeln aktivieren oder deaktivieren kannst:',
                feature: {
                    members: {
                        title: 'Mitgliederverwaltung',
                        desc: 'Mitglieder anlegen, Gruppen zuweisen, Profile pflegen, Erziehungsberechtigte verknüpfen.',
                    },
                    attendance: {
                        title: 'Anwesenheit',
                        desc: 'Übungstermine erstellen, An- und Abmeldung erfassen, Berichte und PDF-Export.',
                    },
                    inventory: {
                        title: 'Inventar',
                        desc: 'Ausrüstung verwalten, Größen zuweisen, Tausch-Anfragen, Inventurprüfungen.',
                    },
                    events: {
                        title: 'Termine',
                        desc: 'Termine planen, Anmeldungen verwalten, nach Gruppe oder Rolle festlegen, wer sich anmelden darf.',
                    },
                    news: {
                        title: 'Neuigkeiten',
                        desc: 'Ankündigungen veröffentlichen, Kommentare, Sichtbarkeit nach Gruppen.',
                    },
                    forms: {
                        title: 'Umfragen',
                        desc: 'Umfragen erstellen mit verschiedenen Fragetypen, Ergebnisse auswerten.',
                    },
                    lostAndFound: {
                        title: 'Fundsachen',
                        desc: 'Verlorene und gefundene Gegenstände melden und zuordnen.',
                    },
                    quiz: {
                        title: 'Quiz',
                        desc: 'Fragenkataloge erstellen, Tests durchführen und Training anbieten.',
                    },
                },
                concepts: 'Wichtige Begriffe',
                conceptsText: 'Damit du die Hilfe-Seiten besser verstehst, hier die wichtigsten Begriffe:',
                conceptStation: 'Wache (Station)',
                conceptStationText: 'Eine Wache ist deine Jugendfeuerwehr oder Gruppe. Jede Wache hat eigene Mitglieder, Einstellungen und Daten.',
                conceptAccount: 'Konto (Account)',
                conceptAccountText: 'Dein persönliches Benutzerkonto mit E-Mail und Passwort. Ein Konto kann Mitglied in mehreren Wachen sein. Jeder Tab im Browser bleibt in der Wache, die er gerade zeigt. So lassen sich zwei Wachen nebeneinander öffnen. Die Adresse einer Seite enthält ihre Wache, ein kopierter Link öffnet also dieselbe Wache.',
                conceptMember: 'Mitglied (Member)',
                conceptMemberText: 'Deine Mitgliedschaft in einer bestimmten Wache. Hier werden deine Rollen, Gruppen und Profildaten gespeichert.',
                conceptGroup: 'Gruppe (Group)',
                conceptGroupText: 'Eine Einteilung innerhalb der Wache, z.B. nach Alter oder Erfahrung. Gruppen können eigene Rollen haben.',
                privacy: 'Datenschutz',
                privacyText: 'Ember nimmt Datenschutz ernst:',
                privacy1: 'Alle Daten bleiben auf dem Server, den du oder dein Betreiber kontrolliert.',
                privacy2: 'Jedes Mitglied kann seine Daten als JSON exportieren (DSGVO-Export).',
                privacy3: 'Beim Löschen eines Mitglieds werden persönliche Daten anonymisiert. Seine Ausrüstung kommt vorher zurück ins Lager, und laufende Vorgänge werden abgebrochen.',
                tip: 'Ember ist Open Source (AGPL-3.0). Du kannst den Quellcode einsehen und eigene Anpassungen vornehmen.',
            },
            permissions: {
                title: 'Berechtigungen & Nutzertypen',
                subtitle: 'Wie das Berechtigungssystem von Ember funktioniert.',
                whatAre: 'Wie funktionieren Berechtigungen?',
                whatAreText: 'Ember trennt zwischen Benutzertypen und Berechtigungen. Jedes Mitglied hat genau einen Benutzertyp, der seine Grundrolle bestimmt. Zusätzlich können einzelne Berechtigungen vergeben werden.',
                whatAreText2: 'Berechtigungen steuern, was ein Mitglied sehen und tun darf. Manche Funktionen sind nur mit bestimmten Berechtigungen sichtbar.',
                overview: 'Die Nutzertypen im Überblick',
                userType: {
                    trial: {
                        name: 'Probe',
                        desc: 'Für Mitglieder auf Probe. Bringt keine eigenen Rechte mit und wird beim Eintritt zum Mitglied.',
                        example: 'Beispiel: Ein Kind, das ein paar Übungsdienste mitmacht, bevor es eintritt.',
                    },
                    member: {
                        name: 'Mitglied',
                        desc: 'Der Standardtyp für alle Mitglieder. Kann das eigene Profil bearbeiten, Anwesenheit sehen und sich zu Terminen anmelden.',
                        example: 'Beispiel: Ein Jugendlicher in der Jugendfeuerwehr.',
                    },
                    guardian: {
                        name: 'Erziehungsberechtigter',
                        desc: 'Kann das Profil und die Daten von zugewiesenen Mitgliedern einsehen und bearbeiten. Sieht auch deren Anmeldungen und Ausrüstung.',
                        example: 'Beispiel: Ein Elternteil, das die Daten seines Kindes verwaltet.',
                    },
                    team: {
                        name: 'Team',
                        desc: 'Für Betreuer und Ausbilder. Hat Anmelde-Berechtigung und kann zusätzliche Berechtigungen erhalten.',
                        example: 'Beispiel: Ein Betreuer oder Jugendwart-Assistent.',
                    },
                    manager: {
                        name: 'Verwalter',
                        desc: 'Hat standardmäßig alle Verwaltungsberechtigungen. Kann Mitglieder einladen, Berechtigungen vergeben und Module konfigurieren.',
                        example: 'Beispiel: Der Jugendwart oder ein Stellvertreter.',
                    },
                    admin: {
                        name: 'Administrator',
                        desc: 'Systemweite Verwaltung (nicht wachengebunden). Kann Wachen erstellen, Instanz-Einstellungen ändern und alle Wachen verwalten.',
                        example: 'Beispiel: Die Person, die den Server betreibt.',
                    },
                },
                hierarchy: 'Benutzertypen und ihre Rechte',
                hierarchyText: 'Jeder Benutzertyp einer Wache bringt Standard-Berechtigungen mit. Der Administrator steht außerhalb der Wachen und verwaltet die ganze Instanz.',
                defaults: {
                    trial: 'keine',
                    member: 'Nutzer (Zugriff auf die Wache)',
                    guardian: 'Anmelden und die zugeordneten Mitglieder verwalten',
                    team: 'Anmelden',
                    manager: 'Anmelden und Stationsadministrator, also alle Berechtigungen der Wache',
                },
                hierarchyText2: 'Welche Berechtigungen ein Benutzertyp zusätzlich mitbringt, legt jede Wache unter Mitglieder → Typberechtigungen selbst fest.',
                management: 'Einzelne Berechtigungen',
                managementText: 'Neben den Benutzertypen können einzelne Berechtigungen gezielt vergeben werden. Jeder Bereich hat eine Berechtigung, die alles darin umfasst, und darunter feinere Stufen:',
                groups: 'Gruppen und Berechtigungen',
                groupsText: 'Gruppen können eigene Berechtigungen zugewiesen bekommen. Alle Mitglieder einer Gruppe erben diese Berechtigungen automatisch.',
                groupsText2: 'Beispiel: Die Gruppe „Ausbilder" bekommt die Berechtigung „Anwesenheitsverwaltung". Jeder in dieser Gruppe kann dann Anwesenheit erfassen.',
                owner: 'Wachen-Eigentümer',
                ownerText: 'Ein Verwalter kann als Eigentümer der Wache festgelegt werden. Der Eigentümer hat besondere Rechte:',
                owner1: 'Dem Eigentümer kann die Berechtigung Stationsadministrator nicht entzogen werden.',
                owner2: 'Nur der Eigentümer kann die Wache löschen.',
                owner3: 'Der Eigentümer kann die Eigentümerschaft an einen anderen Verwalter übertragen.',
                owner4: 'Nur der Eigentümer kann den Beitritt zu einem Verbund beantragen oder zurückziehen.',
                cluster: 'Rollen im Verbund',
                clusterText: 'Ein Verbund hat eigene Rollen, unabhängig von den Wachen darunter: Verbund-Nutzer, die dort eine Aufgabe übernehmen, und Verbund-Administratoren, die den Verbund leiten. Wer auf einer Wache des Verbunds Mitglied oder Verwalter ist, gehört dadurch noch nicht zum Verbund.',
                tip: 'Tipp: Vergib nur so viele Berechtigungen, wie nötig. Nutze einzelne Berechtigungen und Gruppen, um Aufgaben zu verteilen, ohne vollen Zugriff zu geben.',
            },
            modules: {
                title: 'Module & Navigation',
                subtitle: 'Wie Ember aufgebaut ist und wie du dich zurechtfindest.',
                whatAre: 'Was sind Module?',
                whatAreText: 'Ember ist in Module aufgeteilt. Jedes Modul deckt einen bestimmten Bereich ab - zum Beispiel Anwesenheit, Inventar oder Termine.',
                whatAreText2: 'Verwalter können Module ein- und ausschalten. Wenn ein Modul deaktiviert ist, erscheint es nicht in der Seitenleiste und ist für niemanden sichtbar.',
                available: 'Verfügbare Module',
                module: {
                    attendance: {name: 'Anwesenheit', desc: 'Übungstermine erfassen, An-/Abmeldung, Berichte'},
                    events: {name: 'Termine', desc: 'Termine planen, Anmeldungen verwalten'},
                    inventory: {name: 'Inventar', desc: 'Ausrüstung verwalten, Tausch, Inventur'},
                    news: {name: 'Neuigkeiten', desc: 'Ankündigungen und Kommentare'},
                    forms: {name: 'Umfragen', desc: 'Umfragen erstellen und auswerten'},
                    lostAndFound: {name: 'Fundsachen', desc: 'Verlorene Gegenstände melden und zuordnen'},
                    quiz: {name: 'Quiz', desc: 'Fragenkataloge erstellen und Tests durchführen'},
                },
                active: 'Aktiv',
                toggle: 'Module ein-/ausschalten',
                toggleText: 'Als Verwalter findest du die Modul-Einstellungen unter Wache verwalten. Dort kannst du einzelne Module per Schalter aktivieren oder deaktivieren:',
                toggleText2: 'Deaktivierte Module sind komplett ausgeblendet. Keine Daten gehen verloren - wenn du ein Modul wieder aktivierst, sind alle Daten noch da.',
                navigation: 'Navigation in Ember',
                navigationText: 'Ember hat links eine Seitenleiste mit Seiten und Bereichen. Ein Bereich hat einen Pfeil: Ein Klick zeigt nur noch diesen Bereich mit allen seinen Seiten und öffnet seine erste Seite. „Alle Bereiche“ oben führt zur ganzen Liste zurück, ebenso die Escape-Taste. Öffnest du eine Seite über einen Link oder die Schnellsuche, zeigt die Seitenleiste gleich den Bereich, zu dem sie gehört. So findest du dich zurecht:',
                nav1: 'Übersicht - Deine Startseite mit Benachrichtigungen und allem, was gerade wichtig ist. Die Statistiken der Wache stehen unter Monitoring.',
                nav2: 'Die einzelnen Module (Mitglieder, Inventar, Anwesenheit etc.) - je nach aktivierten Modulen. Die Hauptseite eines Bereichs, etwa die Mitgliederliste, ist immer sein erster Eintrag.',
                nav3: 'Profil - Dein Profil, Abwesenheiten und Benachrichtigungen.',
                nav4: 'Verwalten - Einstellungen der Wache (nur für Verwalter).',
                nav5: 'Das Ember-Logo oben links führt zur Startseite von Ember. Rufst du die Startseite '
                    + 'stattdessen über die Adresszeile auf, während du angemeldet bist, landest du wieder '
                    + 'in dem Bereich, in dem du zuletzt gearbeitet hast: Wache, Verband oder Verwaltung.',
                nav6: 'Unten in der Seitenleiste steht, wo du gerade bist. Ein Klick listet alle deine Orte: deine '
                    + 'Wachen, deine Verbände, dein Konto und, wenn du die Instanz verwaltest, die Administration, '
                    + 'jeweils mit der Zahl dessen, was dort auf dich wartet, und wechselt dorthin.',
                nav7: 'Unten rechts sitzen runde Knöpfe: der Fehlerbericht, das Hilfe-Center zur gerade offenen Seite '
                    + 'und, solange eine Einführung offen ist, der Knopf zum Weitermachen.',
                notifications: 'Benachrichtigungen',
                notificationsText: 'Ember informiert dich über wichtige Änderungen per Benachrichtigung auf der Übersicht. Die Zahl neben dem Glockensymbol zeigt, wie viele ungelesene Benachrichtigungen du hast.',
                notificationsText2: 'Du kannst in deinen Einstellungen festlegen, welche Benachrichtigungen du auch per E-Mail erhalten möchtest.',
                tip: 'Du brauchst nicht alle Module gleichzeitig. Fang mit dem an, was ihr am meisten braucht, und aktiviere weitere Module nach und nach.',
            },
            federation: {
                title: 'Föderation',
                subtitle: 'Was geteilte Inhalte von anderen Feuerwehren bedeuten.',
                whatIs: 'Was ist Föderation?',
                whatIsText: 'Deine Feuerwehr kann sich mit anderen Feuerwehren verbinden. Das nennt man Föderation.',
                whatIsText2: 'Wenn zwei Wachen verbunden sind, können sie Lernmaterialien, Quizze und mehr miteinander teilen. So müsst ihr nicht alles selbst erstellen.',
                whatShared: 'Was kann geteilt werden?',
                shared1: 'Wiki - Dateien und Dokumente zum Lernen',
                shared2: 'Quiz-Kataloge - Fragen und Fragenkataloge',
                shared3: 'Prüfungsprotokolle - Vorlagen für Prüfungen',
                shared4: 'Inventar - Ausrüstung ausleihen',
                shared5: 'Termine - Termine der Partnerwache sehen, sich anmelden, kommentieren und Anhänge laden',
                shared6: 'Boards - Aufgaben und Tickets gemeinsam nutzen',
                shared7: 'Neuigkeiten - Beiträge der Partnerwache lesen',
                howRecognize: 'Wie erkenne ich geteilte Inhalte?',
                howRecognizeText: 'Geteilte Inhalte haben ein kleines Badge mit dem Namen der anderen Wache. So siehst du sofort, woher etwas kommt.',
                dummySharedFile: 'Erste-Hilfe-Grundlagen',
                dummySharedDesc: 'Geteilte Wiki-Datei von der Partnerwache.',
                dummyOwnFile: 'Brandbekämpfung Theorie',
                dummyOwnHint: 'Eigene Datei ohne Badge - gehört zu deiner Wache.',
                badgeHint: 'Inhalte mit Badge kommen von einer Partnerwache. Eigene Inhalte haben kein Badge.',
                viewTitle: 'Geteilte Inhalte ansehen',
                viewText: 'Du kannst geteilte Inhalte genauso ansehen wie die Inhalte deiner eigenen Wache. Einfach anklicken und lesen.',
                copyTitle: 'Inhalte kopieren',
                copyText: 'Wiki-Dateien, Quiz-Kataloge und Prüfungsprotokolle kannst du auf deine Wache kopieren, wenn du sie auf deiner Wache bearbeiten darfst. Klicke dazu auf den Kopieren-Button. Andere geteilte Inhalte nutzt du direkt bei der Partnerwache.',
                dummyCopyFile: 'Knoten & Stiche Übersicht',
                dummyCopyDesc: 'Quiz-Katalog zum Kopieren auf deine Wache.',
                copyHint: 'Mit dem Kopieren-Button übernimmst du den Inhalt auf deine eigene Wache.',
                editTitle: 'Kopierte Inhalte bearbeiten',
                editText: 'Sobald du etwas kopiert hast, gehört es zu deiner Wache. Du kannst es dann frei bearbeiten.',
                editText2: 'Änderungen am Original bei der anderen Wache betreffen deine Kopie nicht. Die Kopie ist unabhängig.',
                setupTitle: 'Wer richtet Föderation ein?',
                setupText: 'Partnerschaften richtet ein, wer die Berechtigung Föderationseinstellungen hat; Verwalter haben sie immer. Eine Wache lädt die andere mit einem Code ein, die andere nimmt an. Anfragen lassen sich annehmen oder ablehnen, Partnerschaften pausieren und wieder aufnehmen, und für jeden Partner legst du fest, was geteilt wird. Die Partnerwache kann auch auf einer anderen Ember-Instanz laufen.',
                setupText2: 'Gehört deine Wache zu einem Verbund, wird sie beim Beitritt automatisch mit der Wache des Verbunds verbunden, und mit den anderen Wachen des Verbunds, wenn der Verbund das eingeschaltet hat.',
                tip: 'Wenn du geteilte Wiki-Dateien, Quiz-Kataloge oder Prüfungsprotokolle siehst, die dich interessieren: Kopiere sie auf deine Wache, damit du sie jederzeit bearbeiten und anpassen kannst.',
            },
            hosting: {
                title: 'Ember selbst betreiben',
                subtitle: 'Technische Anleitung zum Hosting einer eigenen Ember-Instanz.',
                whatNeeded: 'Was wird benötigt?',
                whatNeededText: 'Um Ember selbst zu betreiben, brauchst du:',
                installer: 'In einem Befehl installieren',
                installerText: 'Das Installationsskript fragt die Handvoll Dinge ab, die sich zwischen '
                    + 'Installationen unterscheiden, schreibt die Compose-Datei, startet alles und zeigt am '
                    + 'Ende die Zugangsdaten des angelegten Administrators. Eine Wache legt es nicht an: Die '
                    + 'erste gründest du nach der ersten Anmeldung selbst und gibst ihr ihren Namen. So '
                    + 'startest du es:',
                installerPageText: 'Wer lieber klickt als tippt, stellt die Installation vorher zusammen und '
                    + 'nimmt nur einen kurzen Code mit auf den Server.',
                installerPageTitle: 'Installation zusammenstellen',
                installerPageHint: 'Erzeugt einen Code, den das Skript einlöst',
                req: {
                    server: {
                        name: 'Server mit Docker',
                        desc: 'Ein Linux-Server (VPS oder dediziert) mit Docker und Docker Compose. Mindestens 1 GB RAM empfohlen.',
                    },
                    database: {
                        name: 'PostgreSQL-Datenbank',
                        desc: 'Ember speichert alle Daten in PostgreSQL. Version 15 oder neuer, mitgeliefert wird 18.',
                    },
                    mail: {
                        name: 'E-Mail-Server (SMTP)',
                        desc: 'Für Einladungen, Passwort-Reset und Benachrichtigungen. Jeder SMTP-Anbieter funktioniert.',
                    },
                    domain: {
                        name: 'Domain mit HTTPS',
                        desc: 'Eine eigene Domain mit SSL-Zertifikat (z.B. über Let\'s Encrypt). Pflicht für sicheren Betrieb.',
                    },
                },
                docker: 'Installation mit Docker',
                dockerText: 'Ember besteht aus zwei Containern: dem Backend (Java API) und dem Frontend (Nuxt SSR). Der einfachste Weg ist Docker Compose. Das folgende Beispiel enthält Traefik-Labels für automatisches HTTPS:',
                dockerCompose: `services:
  postgres:
    image: postgres:18-alpine
    restart: unless-stopped
    environment:
      POSTGRES_DB: ember
      POSTGRES_USER: ember
      POSTGRES_PASSWORD: sicher-aendern
    volumes:
      - pgdata:/var/lib/postgresql
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ember"]
      interval: 5s
      timeout: 3s
      retries: 10

  ember:
    image: ghcr.io/rainbowdashlabs/ember-backend:latest
    restart: unless-stopped
    stop_grace_period: 30s
    environment:
      API_BASEURL: "https://ember.example.com"
      DB_HOST: postgres
      DB_PORT: "5432"
      DB_USER: ember
      DB_PASSWORD: sicher-aendern
      DB_DATABASE: ember
      DB_SCHEMA: ember_schema
    volumes:
      - ./config:/app/config
      - ./data:/app/data
    depends_on:
      postgres:
        condition: service_healthy
    labels:
      traefik.enable: "true"
      traefik.http.routers.ember-api.rule: >
        Host(\`ember.example.com\`) && PathPrefix(\`/api\`)
      traefik.http.routers.ember-api.entrypoints: websecure
      traefik.http.routers.ember-api.tls.certresolver: letsencrypt
      traefik.http.services.ember-api.loadbalancer.server.port: "8080"

  frontend:
    image: ghcr.io/rainbowdashlabs/ember-frontend:latest
    restart: unless-stopped
    environment:
      NUXT_BACKEND_URL: "http://ember:8080"
    depends_on:
      - ember
    labels:
      traefik.enable: "true"
      traefik.http.routers.ember-web.rule: >
        Host(\`ember.example.com\`)
      traefik.http.routers.ember-web.entrypoints: websecure
      traefik.http.routers.ember-web.tls.certresolver: letsencrypt
      traefik.http.routers.ember-web.priority: "1"
      traefik.http.services.ember-web.loadbalancer.server.port: "3000"

volumes:
  pgdata:`,
                dockerText2: 'Ersetze ember.example.com durch deine Domain. Der API-Router hat eine höhere Priorität, sodass /api-Anfragen ans Backend gehen und alles andere ans Frontend. Starte alles mit docker compose up -d. Beim ersten Start wird automatisch eine Konfigurationsdatei unter config/ erstellt und ein Admin-Konto mit zufälligem Passwort generiert (in der Konsole sichtbar). Die 30 Sekunden bei stop_grace_period geben dem Backend Zeit, beim Anhalten Statistiken und Protokollzeilen zu speichern; ein hartes Beenden verliert die letzten davon.',
                firstStart: 'Erster Start',
                firstStartText: 'Beim ersten Start legt Ember ein Konto an, das die Instanz verwaltet, und '
                    + 'schreibt in die Konsole, womit du dich anmeldest: den Benutzernamen admin und ein '
                    + 'zufälliges Passwort. Eine E-Mail-Adresse hat das Konto noch nicht, denn welche das '
                    + 'sein soll, weißt nur du.',
                firstStartStep1: 'Melde dich mit dem Benutzernamen und dem Passwort aus der Konsole an. Das '
                    + 'Passwort gilt nur für diese eine Anmeldung, du wirst sofort nach einem neuen gefragt.',
                firstStartStep2: 'Danach fragt Ember nach einer E-Mail-Adresse, unter der du wirklich erreichbar '
                    + 'bist. Erst wenn sie hinterlegt ist, kommst du in die Anwendung.',
                firstStartStep3: 'Richte anschließend den Mailversand ein, damit die Adresse auch etwas nützt: '
                    + 'ohne Mailversand erreicht dich weder eine Passwortzurücksetzung noch eine '
                    + 'Sicherheitsmeldung.',
                firstStartWhy: 'Die Adresse ist Pflicht, weil ein Konto, an das niemand schreiben kann, im Ernstfall '
                    + 'nichts wert ist: keine Passwortzurücksetzung, keine Warnung, keine Benachrichtigung. Aus '
                    + 'dem gleichen Grund wird eine erfundene Adresse abgewiesen. Ändern kannst du sie später '
                    + 'jederzeit unter Konto.',
                noMail: 'Solange kein Mailversand eingerichtet ist',
                noMailText: 'Rückfragen, die Ember sonst per E-Mail stellt, kann es dann nicht stellen. Statt auf '
                    + 'eine Antwort zu warten, die nie kommen kann, führt Ember die Handlung sofort aus: ein neues '
                    + 'Konto gilt als bestätigt, eine geänderte Adresse wird direkt übernommen, und eine Wache wird '
                    + 'ohne Rückfrage gelöscht. Sobald ein Mailversand eingerichtet ist, wird wieder nachgefragt. '
                    + 'Links zum Setzen eines Passworts sind davon nicht betroffen: sie übergeben ein Passwort, '
                    + 'statt etwas zu bestätigen, und werden weiterhin nur per E-Mail verschickt.',
                configLinkTitle: 'Konfiguration',
                configLinkText: 'Die vollständige Liste aller Einstellungen und Umgebungsvariablen ist auf einer eigenen Seite zusammengefasst:',
                dataDir: 'Datenverzeichnis',
                dataDirText: 'Das data/ Verzeichnis im Container (im Beispiel oben auf ./data des Hosts gemappt) enthält alle Dateien, die nicht in der Datenbank gespeichert werden:',
                dataLegal: 'Rechtliche Dokumente (Datenschutz, Einwilligung, Nutzungsbedingungen, Impressum) als Markdown. Werden beim ersten Start aus dem Container kopiert und können auf dem Host mit einem Editor bearbeitet werden.',
                dataStation: 'Alle Wachen-Dateien - Seiten-Anhänge, Wiki-Dateien, Board-Anhänge, Fundsachen-Bilder, Quiz-Bilder, Wiki-Icons und -Bilder. Eine Wache pro Unterordner.',
                dataAccount: 'Konto-bezogene Dateien - derzeit nur Profilbilder. Pro Konto ein Unterordner.',
                dataInst: 'Instanz-weite Dateien - Logo-Fragmente und ähnliche Branding-Bilder.',
                dataDiscovery: 'Schlüsselpaar für die Föderation. Geht der private Schlüssel verloren, müssen alle Partner-Wachen die Verbindung neu aufbauen.',
                dataSecrets: 'Der Schlüssel in encryption.key, mit dem Ember gespeicherte Geheimnisse verschlüsselt: die Föderations-Schlüssel der Wachen, Anmeldedaten für ausgelagerten Speicher, Postfach-Passwörter und die Siegel-Schlüssel, mit denen die Wachen PDFs versiegeln, samt der Zertifizierungsstelle, die sie ausstellt. Ember erzeugt ihn beim ersten Start, wenn storage.credentialEncryptionKey nicht gesetzt ist, und legt ihn bewusst nicht in der Datenbank ab: ein Datenbank-Dump allein enthält so nichts Verwendbares. Geht die Datei verloren, sind diese Geheimnisse nicht mehr lesbar und alle Föderationen müssen neu aufgebaut werden. Auch die Siegel-Schlüssel lassen sich dann nicht mehr öffnen, und keine Wache kann versiegeln. Neue Siegel-Schlüssel gibt es erst, wenn ein Administrator die alten unter Einstellungen → Sicherheit → Siegel-Schlüssel aufgibt. Von selbst tut Ember das nie, weil ein nur falsch eingetragener Schlüssel genauso aussieht. Schon versiegelte Dokumente bleiben über die im Dokument eingebettete Zertifikatskette gültig, einen alten Siegel-Schlüssel kann Ember aber nicht mehr sperren.',
                dataMaps: 'Karten-Tile-Cache. Reine Caches, dürfen verloren gehen - werden bei Bedarf neu geladen.',
                dataDirText2: 'Beim ersten Start werden Vorlagen für die rechtlichen Dokumente automatisch aus dem Container kopiert, wenn sie noch nicht vorhanden sind.',
                dataDirText3: 'Wache-Inhalte können wahlweise auf einem entfernten Speicher (S3, SMB, SFTP) liegen statt auf der lokalen Festplatte. Dann sind die Dateien dort und nicht im data/ Verzeichnis. Die Einstellung erfolgt entweder über die Admin-Oberfläche (Instanz-Standard) oder pro Wache durch deren Verwalter.',
                reverseProxy: 'Reverse Proxy',
                reverseProxyText: 'Der Frontend-Container lauscht auf Port 3000 und reicht /api selbst an das Backend (Port 8080) weiter. Für den Produktivbetrieb solltest du einen Reverse Proxy davor schalten:',
                proxy1: 'Nginx, Caddy oder Traefik als Reverse Proxy verwenden und auf Port 3000 des Frontends zeigen lassen.',
                proxy2: 'HTTPS mit SSL-Zertifikat (z.B. Let\'s Encrypt) einrichten.',
                security: 'Sicherheitshinweise',
                securityText: 'Ember verarbeitet personenbezogene Daten von Minderjährigen. Stelle sicher, dass dein Server aktuell und sicher konfiguriert ist. Verwende starke Passwörter, halte das System aktuell und erstelle regelmäßige Backups.',
                updates: 'Updates',
                updatesText: 'Ember wird als Docker-Image bereitgestellt. Zum Aktualisieren:',
                updatesText2: 'Ziehe das neueste Image mit docker compose pull und starte neu mit docker compose up -d. Datenbank-Migrationen laufen automatisch beim Start.',
                autoUpdate: 'Automatisch aktualisieren',
                autoUpdateText: 'Wer nicht selbst daran denken will, überlässt das einem Cronjob. Diese Zeile, mit crontab -e eingetragen, holt zu jeder vollen Stunde das neueste Image, startet neu, sobald es eines gibt, und räumt das abgelöste Image weg:',
                autoUpdateCron: '0 * * * * cd ~/ember && docker compose pull -q && docker compose up -d && docker image prune -f --filter label=org.opencontainers.image.source=https://github.com/rainbowdashlabs/ember',
                autoUpdateText2: 'Den Pfad auf das Verzeichnis mit der compose.yaml anpassen. Das hilft nur mit einer mitlaufenden Version wie latest, eine feste Versionsnummer bleibt, wo sie ist. Der Installer richtet den Cronjob auf Wunsch gleich selbst ein.',
                backups: 'Backups',
                backupsText: 'Sichere regelmäßig die folgenden Bereiche. Ein vollständiges Backup besteht aus allen vieren - fehlt einer, kann der Stand nach einem Crash nicht wiederhergestellt werden.',
                backupDbTitle: 'Datenbank',
                backupDb: 'Die PostgreSQL-Datenbank, am einfachsten mit pg_dump (oder einem Volumen-Snapshot des pgdata-Volumens, wenn der Container gestoppt ist). Enthält Konten, Mitglieder, Termine, Anwesenheit, Inventar - der Großteil der Anwendungsdaten.',
                backupConfigTitle: 'Konfigurations-Ordner',
                backupConfig: 'Der auf den Container gemappte config/ Ordner. Enthält die config.yaml mit allen Einstellungen und den Schlüsseln, die Ember beim ersten Start erzeugt, sowie verschlüsselte Anmeldedaten für ausgelagerten Speicher (S3, SMB, SFTP), falls die Admin-Oberfläche zum Setzen verwendet wurde.',
                backupDataTitle: 'Daten-Ordner',
                backupData: 'Der auf den Container gemappte data/ Ordner. Enthält alles aus dem Datenverzeichnis oben - rechtliche Dokumente, hochgeladene Dateien (sofern lokal gespeichert), den Discovery-Schlüssel, den Verschlüsselungs-Schlüssel in data/secrets/ und Logo-Fragmente. Ein Datenbank-Backup ohne diesen Ordner ist nur zur Hälfte brauchbar: die verschlüsselten Föderations-Schlüssel, Siegel-Schlüssel und Anmeldedaten darin lassen sich ohne data/secrets/encryption.key nicht mehr lesen. Wenn Wache-Dateien auf S3/SMB/SFTP liegen, brauchst du zusätzlich ein Backup beim jeweiligen Anbieter.',
                backupSecretsTitle: 'Schlüssel',
                backupSecrets: 'Token-Pepper und 2FA-Schlüssel erzeugt Ember beim ersten Start selbst und schreibt sie in die config.yaml. Den Verschlüsselungs-Schlüssel legt Ember als data/secrets/encryption.key im Daten-Ordner an, sofern storage.credentialEncryptionKey nicht gesetzt ist; ein gesetzter Wert hat immer Vorrang. Setzt du Schlüssel per Umgebungsvariable, sichere sie zusätzlich außerhalb des Servers (z.B. im Passwort-Manager). Ohne den 2FA-Schlüssel ist keine Authenticator-App mehr lesbar, ohne den Verschlüsselungs-Schlüssel weder eine gespeicherte Speicher-Anmeldung noch ein Föderations- oder Siegel-Schlüssel, und ohne den Token-Pepper sind alle Sitzungen ungültig.',
                backupsRemoteText: 'Hinweis: Wenn Wache-Dateien auf einem entfernten Speicher (S3, SMB, SFTP) liegen, sind sie nicht im data/ Ordner. Sorge dafür, dass der Anbieter dort sein eigenes Backup hat oder erstelle es selbst.',
                tip: 'Teste Updates und Backup-Wiederherstellung zuerst in einer Testumgebung, bevor du dich im Notfall darauf verlassen musst.',
            },
            configuration: {
                title: 'Konfiguration & Umgebungsvariablen',
                subtitle: 'Alle Einstellungen der config.yaml und ihre passenden Umgebungsvariablen.',
                fileTitle: 'Konfigurationsdatei',
                fileText: 'Die zentrale Konfiguration liegt in config/config.yaml. Beim ersten Start wird sie mit Standardwerten automatisch erstellt und kann anschließend mit einem Editor angepasst werden.',
                fileText2: 'Jeder Wert in der config.yaml kann zusätzlich über eine Umgebungsvariable überschrieben werden - siehe Abschnitt unten. Die wichtigsten Bereiche sind:',
                fileDb: 'Datenbank (database.*)',
                fileDbText: 'Host, Port, Datenbankname, Benutzername und Passwort für PostgreSQL.',
                fileMail: 'E-Mail-Versand (mailing.*)',
                fileMailText: 'Die Liste der Mailanbieter der Instanz, Sammelmail-Intervall und Webhook-Schlüssel. Die Anbieter pflegst du am einfachsten unter Administration → E-Mail. Jede Wache kann zusätzlich eigene Anbieter eintragen.',
                fileUrl: 'Base URL (api.baseUrl)',
                fileUrlText: 'Die öffentliche URL deiner Instanz (z.B. https://ember.deine-feuerwehr.de). Wird für Links in E-Mails und in der Föderation verwendet.',
                fileAuth: 'Authentifizierung (auth.*)',
                fileAuthText: 'Sitzungsdauer, Token-Gültigkeit, Token-Länge, Pepper für Token-Hashing, Zwei-Faktor-Anmeldung, Passkeys und Have-I-Been-Pwned-Anbindung. Pepper und 2FA-Schlüssel erzeugt Ember beim ersten Start selbst.',
                fileStorage: 'Speicher (storage.*)',
                fileStorageText: 'Standard-Kontingente pro Wache, Kompressions-Schalter, Bildvarianten und der Backend-Typ (lokal, S3, SMB oder SFTP). Auch der AES-Schlüssel zur Verschlüsselung von wache-eigenen Speicher-Anmeldedaten, den Ember beim ersten Start selbst erzeugt.',
                fileMetrics: 'Metriken (metrics.*)',
                fileMetricsText: 'Wie lange Zugriffs- und Traffic-Statistiken aufbewahrt werden und in welchem Intervall sie aus dem Speicher in die Datenbank geschrieben werden.',
                fileNetwork: 'Netzwerk (network.*)',
                fileNetworkText: 'Vertrauenswürdige Reverse-Proxy-IP-Bereiche und Cloudflare-Schalter - wichtig, damit die echte Besucher-IP korrekt erkannt wird.',
                envVarsTitle: 'Umgebungsvariablen',
                envVarsText: 'Umgebungsvariablen werden über die Docker-Compose-Datei gesetzt und überschreiben die Werte aus der Konfigurationsdatei. Sie sind der einfachste Weg, Ember für deine Umgebung anzupassen, ohne die config.yaml direkt zu bearbeiten.',
                envVarsText2: 'Jeder Eintrag unten zeigt den Variablen-Namen, den zugehörigen Schlüssel in der config.yaml und den Standardwert.',
                envDefault: 'Standard',
                envConfigKey: 'config.yaml',
                envConfigOnly: 'nur in config.yaml',
                envGroupDb: 'Datenbank (Backend)',
                envGroupApi: 'API-Server (Backend)',
                envGroupMailing: 'E-Mail-Versand (Backend)',
                envGroupMailingNote: 'Die Mailanbieter selbst stehen als Liste unter mailing.providers und werden unter Administration → E-Mail gepflegt. Dafür gibt es keine Umgebungsvariablen.',
                envGroupMailSmtp: 'E-Mail: Einzelanbieter aus älteren Konfigurationen (Backend)',
                envGroupMailSmtpNote: 'So wurde ein Anbieter eingetragen, bevor es die Anbieterliste gab. Ember liest diese Werte, bis die Anbieter einmal unter Administration → E-Mail gespeichert werden, danach nicht mehr. Anbieter und Serveradresse lassen sich nur in der config.yaml setzen.',
                envGroupAuth: 'Authentifizierung (Backend)',
                envGroupHibp: 'Have-I-Been-Pwned (Backend)',
                envGroupHibpNote: 'Anbindung an die k-anonymous Breach-Prüfung von haveibeenpwned.com. Konfiguration nur in der config.yaml.',
                envGroupTwoFactor: 'Zwei-Faktor-Authentifizierung (Backend)',
                envGroupTwoFactorNote: 'Globale 2FA-Einstellungen sowie TOTP-, Backup-Code-, WebAuthn- und Passkey-Konfiguration. Die allgemeinen 2FA-Felder heißen als Umgebungsvariable TWOFACTORSETTINGS_*; TOTP und Backup-Codes lassen sich nur in der config.yaml setzen.',
                envGroupStorage: 'Speicher: Kontingente & Schlüssel (Backend)',
                envGroupStorageNote: 'Standard-Kontingente und Größenlimits für hochgeladene Dateien, dazu der Schlüssel für die Speicher-Anmeldedaten der Wachen.',
                envGroupStorageCompress: 'Speicher: Kompression & Bildvarianten (Backend)',
                envGroupStorageCompressNote: 'Optionale verlustfreie Kompression beim Upload, sowie die Generierung kleinerer Bildvarianten (für schnelleres Laden öffentlicher Seiten).',
                envGroupStorageBackend: 'Speicher-Backend: Verbindungsdaten (Backend)',
                envGroupStorageBackendNote: 'Wahl und Verbindungsdaten des Instanz-Standard-Speichers (LOCAL, S3, SMB, SFTP). Nur in der config.yaml setzbar. Alternativ können diese Werte auch komfortabler über die Admin-Oberfläche unter Speicher → Backend gesetzt werden - dort werden Anmeldedaten verschlüsselt zurück in die config.yaml geschrieben.',
                envGroupNetwork: 'Netzwerk / Reverse Proxy (Backend)',
                envGroupNetworkNote: 'Welche Forwarded-For-Header dem Reverse Proxy vertraut werden - wichtig, damit Rate Limits und Logs die richtige Besucher-IP zeigen.',
                envGroupMetrics: 'Metriken & Aufbewahrung (Backend)',
                envGroupMetricsNote: 'Wie lange Statistik-Daten gespeichert werden. Kürzer = weniger Speicher, weniger Auswertungs-Historie.',
                envGroupOperations: 'Betrieb & Aufbewahrung (Backend)',
                envGroupMailImport: 'Dokumente aus Postfächern (Backend)',
                envGroupDocuments: 'Erstellte Dokumente (Backend)',
                envGroupDocumentsNote: 'Die Standardschrift erstellter Dokumente. Ohne sie druckt Ember in Liberation Sans.',
                envGroupSigning: 'Siegel und Zeitstempel (Backend)',
                envGroupSigningNote: 'Zeitstempel für die Siegel, mit denen die Wachen Dokumente versiegeln. Für den Zeitstempel eines Siegels fragt Ember öffentliche Zeitstempeldienste der Reihe nach und schickt ihnen nur einen Hashwert des Dokuments. Außerdem lädt Ember die öffentlichen Sperrlisten der Zeitstempeldienste und fragt deren Statusdienste (OCSP) nach dem Stand ihrer Zertifikate. Dabei geht nur die Seriennummer eines Zertifikats hinaus, keine Daten aus dem Dokument. Ein Zeitstempel zählt nur, wenn sein Zertifikat zur Stammzertifizierungsstelle führt, die für diesen Dienst hinterlegt ist; sonst fragt Ember den nächsten Dienst. Für die voreingestellten Dienste bringt Ember diese Stammzertifikate mit. Ein selbst ergänzter Dienst braucht sein Stammzertifikat als Datei unter signing.timestampRoots, sonst wird er nie gefragt. Für eine Instanz ohne Internetzugang die Zeitstempel abschalten. Wer ein versiegeltes Dokument prüfen will, lädt es ohne Anmeldung auf der Seite /verify hoch (Dokument prüfen, auch unten auf den öffentlichen Seiten einer Wache verlinkt); die Datei wird dabei nicht gespeichert. Unabhängig von dieser Installation vergleicht man den SHA-256-Fingerabdruck der Zertifizierungsstelle im Dokument mit dem auf der öffentlichen Seite der Wache. Zertifikat und Sperrliste der Zertifizierungsstelle sind ohne Anmeldung abrufbar, unter /api/v1/public/signing/ca/ mit der Seriennummer und der Endung .crt oder .crl. Die Adresse der Sperrliste steht auch in jedem Siegel-Zertifikat einer Wache.',
                envGroupDefaultFont: 'Standardschrift (Container)',
                envGroupDefaultFontNote: 'Diese Variablen liest der Backend-Container beim Start, bevor Ember startet. Er lädt die Schrift Berlin Type herunter, prüft die Datei und legt den normalen und den fetten Schnitt im Verzeichnis der Standardschrift ab (DOCUMENTS_DEFAULTFONTDIR, im Docker-Image /app/data/default-font), dazu dieselben zwei Schnitte als Webschrift, in der der Editor einer Vorlage den Text zeigt. Liegen sie dort schon, lädt er nichts. Klappt der Download nicht, startet Ember trotzdem und druckt in Liberation Sans. Die Schrift ist nicht Teil von Ember und wird deshalb nicht mitgeliefert.',
                envGroupFederation: 'Föderation (Backend)',
                envGroupTheming: 'Design (Backend)',
                envGroupLogging: 'Logausgabe (Backend)',
                envGroupTools: 'Externe Programme (Backend)',
                envGroupToolsNote: 'Pfade zu externen Programmen. Im offiziellen Docker-Image sind alle vorinstalliert und müssen nicht überschrieben werden.',
                envGroupFrontend: 'Frontend',
                envGroupFrontendNote: 'Diese Variablen werden vom Frontend-Container gelesen - sie haben keinen Schlüssel in der config.yaml.',
                envGroupDemo: 'Demo-Modus (Backend)',
                envGroupDemoNote: 'Diese Variablen sind nur relevant, wenn du eine öffentliche Demo-Instanz betreibst. Im normalen Betrieb kannst du sie ignorieren.',
                envGroupDocker: 'Docker / Compose',
                envGroupDockerNote: 'Diese Variablen werden in der compose.yaml oder der .env daneben gesetzt und steuern die Container-Konfiguration - sie haben keinen Schlüssel in der config.yaml.',
                envTip: 'Umgebungsvariablen haben immer Vorrang vor den Werten in der config.yaml. So kannst du z.B. pro Umgebung (Test, Produktion) unterschiedliche Datenbank-Zugangsdaten setzen, ohne die Konfigurationsdatei zu ändern.',
                tip: 'Wenn du eine Einstellung in der config.yaml nicht findest: prüfe, ob sie über eine Umgebungsvariable gesetzt ist - diese hat Vorrang.',
                settings: {
                    database: {
                        host: 'Die Adresse des PostgreSQL-Servers. Bei Docker Compose ist das der Name des Datenbank-Containers (z.B. "postgres").',
                        port: 'Der Port, auf dem PostgreSQL erreichbar ist. Der Standardport von PostgreSQL ist 5432.',
                        user: 'Der Benutzername für die Datenbank-Anmeldung. Muss mit dem PostgreSQL-Benutzer übereinstimmen.',
                        password: 'Das Passwort für die Datenbank-Anmeldung. Unbedingt ändern - verwende ein sicheres, zufälliges Passwort!',
                        database: 'Der Name der Datenbank, die Ember verwenden soll. Ember legt sie nicht selbst an; der mitgelieferte PostgreSQL-Container erstellt sie über POSTGRES_DB.',
                        schema: 'Das Datenbankschema innerhalb der Datenbank. Normalerweise musst du das nicht ändern.',
                        poolSize: 'Wie viele gleichzeitige Verbindungen Ember zur Datenbank offen hält. Ein höherer Wert erlaubt mehr parallele Anfragen, verbraucht aber mehr Arbeitsspeicher.',
                    },
                    api: {
                        host: 'Die Netzwerkadresse, auf der der Backend-Server lauscht. 0.0.0.0 bedeutet "auf allen Adressen" - das ist die richtige Einstellung in Docker.',
                        port: 'Der Port, auf dem die Backend-API erreichbar ist. Wird intern im Docker-Netzwerk verwendet.',
                        baseUrl: 'Die öffentliche URL deiner Ember-Instanz (z.B. https://ember.deine-feuerwehr.de). Wird für Links in E-Mails und Einladungen verwendet. Sehr wichtig für den Produktivbetrieb!',
                        demoUrl: 'URL der öffentlichen Demo-Instanz, auf die von Login- und Marketing-Seiten verlinkt wird. Wenn du selbst hostest, kannst du das auf deine eigene Demo zeigen lassen oder den Standard belassen.',
                        allowedOrigins: 'Komma-getrennte Liste zusätzlich erlaubter Frontend-URLs (CORS). Standardmäßig ist nur die API_BASEURL erlaubt - setze diese Variable nur, wenn du z.B. eine zweite Domain für dasselbe Backend nutzt.',
                        maxImageSizeBytes: 'Maximale Dateigröße für hochgeladene Bilder in Bytes. Der Standard ist 5 MB (5242880 Bytes). Erhöhe diesen Wert, wenn Nutzer größere Bilder hochladen sollen.',
                        maxUploadSizeBytes: 'Maximale Größe einer hochgeladenen Datei in Bytes, für alles außer Bildern. Standard 50 MB.',
                        maxRequestSizeBytes: 'Maximale Größe einer ganzen Anfrage in Bytes. Muss etwas über der Upload-Grenze liegen. Standard 60 MB.',
                        privacyPolicyDir: 'Verzeichnis, in dem der Datenschutz-Text als Markdown liegt. Standard liegt im data/-Volumen und ist persistent.',
                        consentDir: 'Verzeichnis, in dem der Einwilligungs-Text liegt. Wie beim Datenschutz-Verzeichnis.',
                        tosDir: 'Verzeichnis, in dem die Nutzungsbedingungen liegen. Wie beim Datenschutz-Verzeichnis.',
                        imprintDir: 'Verzeichnis, in dem das Impressum liegt. Wie beim Datenschutz-Verzeichnis.',
                        placeholderFile: 'Datei, in der die Werte der Platzhalter in den rechtlichen Dokumenten gespeichert werden.',
                        httpGzipEnabled: 'Komprimiert JSON-, HTML-, CSS- und ähnliche Antworten vor dem Versand. Spart deutlich Bandbreite. Nur abschalten, wenn der Reverse Proxy davor schon komprimiert.',
                        httpGzipLevel: 'Kompressionsstufe 0–9. 6 ist der gute Mittelweg zwischen CPU-Aufwand und Größeneinsparung. Höher bei knapper Bandbreite, niedriger bei sehr kleiner Hardware.',
                        httpGzipMinSizeBytes: 'Antworten unterhalb dieser Byte-Größe werden nicht komprimiert (lohnt sich nicht). Standard ~1 KB.',
                    },
                    mailing: {
                        provider: 'Der Anbieter: NONE, SMTP (eigener Server), RAPIDMAIL, TWILIO, SWEEGO oder BREVO.',
                        smtp: {
                            host: 'Hostname des SMTP-Servers (z.B. smtp.gmail.com).',
                            port: 'Port des SMTP-Servers. Typisch sind 587 (STARTTLS), 465 (SMTPS) oder 25 (Klartext).',
                            ssl: 'Nur für die alte Form der Mail-Einstellungen. true verschlüsselt ab Verbindungsaufbau (Port 465), false verlangt STARTTLS, das der Server anbieten muss. Für einen Server ohne Verschlüsselung in der Verwaltung beim Anbieter „Unverschlüsselt" wählen.',
                        },
                        user: 'Der Benutzername für die SMTP-Anmeldung. Oft ist das die vollständige E-Mail-Adresse.',
                        password: 'Das Passwort für die SMTP-Anmeldung. Bei manchen Anbietern (z.B. Gmail) brauchst du ein App-Passwort statt deines normalen Passworts.',
                        apiKey: 'API-Schlüssel für API-basierte Mail-Versender (alternativ zu Benutzername/Passwort). Wird nur von bestimmten Anbietern verwendet.',
                        senderAddress: "Die Absender-E-Mail-Adresse, die Empfänger sehen (z.B. noreply{'@'}deine-feuerwehr.de).",
                        senderName: 'Der Absendername, der neben der E-Mail-Adresse angezeigt wird.',
                        properties: 'Zusätzliche freie SMTP-Properties als Schlüssel-Wert-Paare (z.B. starttls-Schalter, Authentifizierungs-Mechanismen). Wird selten gebraucht - nur bei Sonderanforderungen des Mailservers nötig.',
                        dailySendLimit: 'Maximale Anzahl an E-Mails, die pro Tag versendet werden. Schützt vor versehentlichem Massenversand.',
                        notificationDigestIntervalMinutes: 'Mindestabstand in Minuten zwischen zwei Sammelmails an dieselbe Wache. 0 schaltet die Sammelmail ab. Wird nur beim Start gelesen. Standard ist 60 Minuten.',
                        webhookSecret: 'Schlüssel in der Adresse, an die Anbieter Rückmeldungen zur Zustellung schicken. Leer schaltet die Rückmeldungen ab.',
                        providers: 'Die Mailanbieter der Instanz in der Reihenfolge, in der sie versucht werden, jeweils mit Anbieter, Server, Zugangsdaten, Absender, Versuchen und Tageslimit. Wird unter Administration → E-Mail gepflegt.',
                        fallbacks: 'Die weiteren Anbieter aus älteren Konfigurationen, die nach dem hier eingetragenen Einzelanbieter versucht wurden. Ember liest sie, bis die Anbieter einmal unter Administration → E-Mail gespeichert werden, und schreibt sie danach nicht mehr.',
                        attempts: 'Wie oft dieser Anbieter versucht wird, bevor der nächste übernimmt.',
                        sweegoWebhookSecret: 'Signaturschlüssel, den Sweego für seinen Webhook ausgibt. Ist er gesetzt, prüft Ember jede Rückmeldung von Sweego damit.',
                        stationShare: 'Wie viel Prozent vom Tageslimit jedes Mailanbieters der Instanz alle Wachen zusammen nutzen dürfen, denen die Verwaltung die Anbieter der Instanz freigegeben hat. Der Rest bleibt für die Mails der Instanz selbst frei. Anbieter ohne Tageslimit begrenzt das nicht. Standard ist 50.',
                    },
                    auth: {
                        tokenBytes: 'Länge der generierten Sicherheits-Token in Bytes. Ein höherer Wert ist sicherer, aber 32 Bytes sind bereits sehr sicher.',
                        verifyTokenHours: 'Wie viele Stunden ein E-Mail-Bestätigungslink gültig ist (z.B. bei der Registrierung).',
                        passwordTokenHours: 'Wie viele Stunden ein Passwort-Link aus einer Einladung oder einem Zurücksetzen durch die Verwaltung gültig ist.',
                        resetTokenHours: 'Wie viele Stunden ein selbst angeforderter Link zum Zurücksetzen des Passworts gültig ist. Bewusst kurz, Standard eine Stunde.',
                        setupTokenDays: 'Wie viele Tage ein Link zum Einrichten eines neuen Kontos gültig ist. Höchstens 30 Tage.',
                        managedLoginNoticeMinutes: 'Wie viele Minuten Ember wartet, bevor es ein Mitglied über eine geänderte Anmeldeberechtigung durch Erziehungsberechtigte informiert. Wird die Änderung in dieser Zeit zurückgenommen, geht keine Mail raus.',
                        sessionMinutes: 'Wie lange eine Sitzung auf einem Gerät gilt, das beim Anmelden als vertrauenswürdig markiert wurde (in Minuten). Standard 30 Tage.',
                        untrustedSessionMinutes: 'Wie lange eine Sitzung auf einem nicht markierten Gerät gilt (in Minuten). Standard eine Stunde, nie länger als die Sitzung auf vertrauenswürdigen Geräten.',
                        tokenPepper: 'Zusätzliches serverseitiges Geheimnis, das in die Hash-Berechnung von Sitzungs- und Recovery-Token einfließt. Wird beim ersten Start erzeugt und in der config.yaml gespeichert. Beim Verlust werden alle bestehenden Sitzungen ungültig.',
                        hibp: {
                            enabled: 'Ob neue Passwörter beim Setzen und nach jedem erfolgreichen Login asynchron gegen haveibeenpwned.com geprüft werden. Standardmäßig aktiv.',
                            staleAfterDays: 'Wie viele Tage zwischen zwei Hintergrund-Prüfungen für dasselbe Passwort mindestens vergehen müssen. Verhindert, dass jeder Login einen externen API-Call auslöst.',
                            endpoint: 'Die HIBP-Range-API-URL. Standardmäßig die offizielle Cloudflare-gehostete Variante.',
                            timeoutSeconds: 'Verbindungs- und Lese-Timeout je HIBP-Anfrage in Sekunden. Bleibt die Antwort aus, wird die Prüfung übersprungen, statt den Login zu blockieren.',
                        },
                        twoFactor: {
                            enabled: 'Ob 2FA instanzweit überhaupt verfügbar ist. Schalte das nur ab, wenn 2FA bewusst nicht angeboten werden soll.',
                            secretKey: 'Symmetrischer Schlüssel zur Verschlüsselung der TOTP-Secrets. Wird beim ersten Start erzeugt und in der config.yaml gespeichert. Geht er verloren, sind alle eingerichteten Authenticator-Apps unbrauchbar.',
                            stepUpFreshnessSeconds: 'Wie viele Sekunden eine 2FA-Bestätigung als „frisch" gilt, bevor sensible Aktionen erneut bestätigt werden müssen. Standard 5 Minuten.',
                            localProofFreshnessSeconds: 'Wie viele Sekunden eine Bestätigung zum Freigeben eines neuen Geräts gilt. Bewusst kurz. Standard 2 Minuten.',
                            trustedDeviceMaxDays: 'Maximaldauer in Tagen, die ein als „vertrauenswürdig" markiertes Gerät 2FA überspringen darf. Hartes Maximum 30 Tage.',
                            enrollmentGraceDays: 'Karenzfrist in Tagen, nach der ein erzwungenes 2FA-Setup für einen Account verlangt wird. Hartes Maximum 7 Tage.',
                            totp: {
                                digits: 'Länge der TOTP-Codes. Standard 6 Stellen; einige Authenticator-Apps können auch 8 Stellen.',
                                periodSeconds: 'Gültigkeitsdauer eines TOTP-Codes in Sekunden. Standard 30.',
                                algorithm: 'Hash-Algorithmus für TOTP. Standard SHA1 (TOTP-Standard); SHA256/SHA512 ebenfalls möglich.',
                                driftWindow: 'Wie viele Perioden (jeweils periodSeconds) vor und nach dem aktuellen Code zusätzlich akzeptiert werden, um leichte Uhren-Abweichungen auszugleichen.',
                                issuer: 'Anzeige-Name in der Authenticator-App. Erscheint zusammen mit der Konto-E-Mail beim Scannen des QR-Codes.',
                            },
                            backupCodes: {
                                count: 'Wie viele einmalig nutzbare Backup-Codes pro Konto bei der 2FA-Einrichtung erzeugt werden.',
                            },
                        },
                        webauthn: {
                            rpId: 'Domain, an die WebAuthn-Anmeldedaten (Passkeys und Sicherheitsschlüssel) gebunden sind. Sollte der Haupt-Hostname der Instanz sein (z.B. ember.deine-feuerwehr.de, ohne Schema oder Pfad). Zog von auth.twoFactor.webauthn hierher um; der alte Ort wird noch ein Release lang gelesen.',
                            rpName: 'Anzeigename, den der Browser beim Passkey- oder Sicherheitsschlüssel-Dialog zeigt.',
                            attestation: 'WebAuthn-Attestation-Stufe. "none" ist Standard und für die meisten Deployments ausreichend.',
                            timeoutSeconds: 'Wie lange (in Sekunden) der Browser auf die Antwort des Authenticators wartet, bevor abgebrochen wird.',
                        },
                        passkeys: {
                            mode: 'Wie weit diese Instanz mit Passkeys geht: OFF, OPTIONAL, ENCOURAGED, PREFERRED oder PASSWORDLESS. Standard OPTIONAL.',
                            printAdminEnrollmentLink: 'Rettung für einen ausgesperrten Administrator einer passwortlosen Instanz: Beim nächsten Start landet ein einmaliger Passkey-Einrichtungslink im Log (eine Stunde gültig, tötet den vorherigen). Danach wieder entfernen.',
                        },
                        deviceHandshake: {
                            requestBurst: 'Wie viele Anfragen zum Anmelden eines Geräts über ein anderes Gerät eine Netzwerkadresse auf einmal stellen darf, bevor sie gebremst wird.',
                            requestsPerMinute: 'Wie viele solcher Anfragen pro Minute und Netzwerkadresse nachwachsen. Hinter einem gemeinsamen Router (Schule, Büro, Gerätehaus) teilen sich alle diese Grenze.',
                            pollBurst: 'Wie oft das wartende Gerät auf einmal nachfragen darf, ob die Anmeldung bestätigt wurde.',
                            pollsPerMinute: 'Wie viele dieser Nachfragen pro Minute und Netzwerkadresse nachwachsen.',
                            enrolmentBurst: 'Wie viele Geräte-Einrichtungen eine Netzwerkadresse auf einmal abschließen darf.',
                            enrolmentsPerMinute: 'Wie viele Geräte-Einrichtungen pro Minute und Netzwerkadresse nachwachsen.',
                        },
                    },
                    demo: {
                        dev: 'Aktiviert den Entwicklungsmodus der Demo. Es werden Demo-Konten erstellt, aber die Daten werden nicht automatisch zurückgesetzt.',
                        idleResetMinutes: 'Wie viele Minuten ohne Aktivität vergehen müssen, bevor die Demo-Daten automatisch zurückgesetzt werden.',
                        enabled: 'Aktiviert den Demo-Modus. In diesem Modus werden bestimmte Aktionen (wie das Löschen von Wachen) blockiert und die Daten werden regelmäßig zurückgesetzt.',
                        federationForceHttp: 'Erzwingt, dass die Föderations-Kommunikation innerhalb derselben Instanz über HTTP statt über direkte Aufrufe läuft. Nur für Entwicklung und Tests relevant.',
                        stableSessionTokens: 'Gibt Demo-Konten eine Sitzung, die einen Neustart übersteht. Für Tests mit mehreren Browsern als dieselbe Person abschalten.',
                    },
                    theming: {
                        defaultTheme: 'Das Standard-Farbschema für neue Nutzer und nicht angemeldete Besucher (z.B. "ember").',
                        defaultFeel: 'Das Standard-Design für Ecken und Formen. "ROUNDED" verwendet abgerundete Ecken, "CORNERS" verwendet eckige.',
                        lockFeel: 'Wenn auf true gesetzt, können Wachen das Design (rund/eckig) nicht mehr ändern - es gilt instanzweit das Standard-Design.',
                    },
                    storage: {
                        defaultTotal: 'Standard-Gesamtkontingent pro Wache (Summe über alle Kategorien). Wird beim Anlegen einer neuen Wache angewendet und kann pro Wache überschrieben werden.',
                        defaultKb: 'Standard-Kontingent für Wiki-Dateien pro Wache.',
                        defaultBoard: 'Standard-Kontingent für Board-Anhänge pro Wache.',
                        defaultImages: 'Standard-Kontingent für hochgeladene Bilder pro Wache (Fundsachen, Quiz-Bilder, Wiki-Bilder).',
                        defaultPages: 'Standard-Kontingent für Seiten-Anhänge pro Wache.',
                        defaultPerFile: 'Maximale Größe einer einzelnen hochgeladenen Datei.',
                        defaultPerImage: 'Maximale Größe eines einzelnen hochgeladenen Bildes.',
                        warningThresholdPercent: 'Prozentsatz der Belegung, ab dem eine Warnung im Wache-Speicher angezeigt wird. Standard 80%.',
                        compressPresentations: 'Komprimiert hochgeladene Präsentationen (PowerPoint, Impress) verlustfrei. Spart typisch 10–25% Plattenplatz.',
                        compressOfficeDocs: 'Erweitert die Präsentations-Kompression auf weitere Office-Dateien (Word, Excel, Writer, Calc). Gleiche verlustfreie Methode.',
                        compressPdfs: 'Komprimiert hochgeladene PDFs verlustfrei mit qpdf. Wird übersprungen, wenn qpdf nicht installiert ist.',
                        compressTextFiles: 'Komprimiert Text-, Markdown-, JSON-, XML- und YAML-Uploads auf der Festplatte mit gzip.',
                        compressThreshold: 'Mindestgröße einer Datei, ab der Kompression überhaupt versucht wird. Kleinere Dateien werden nicht komprimiert (lohnt sich nicht).',
                        reconciliationIntervalHours: 'Wie oft (in Stunden) Ember im Hintergrund die tatsächliche Speicher-Belegung mit den gespeicherten Zählern abgleicht. Korrigiert kleine Abweichungen, falls sie auftreten.',
                        imageVariantsEnabled: 'Erzeugt beim Upload kleinere Varianten jedes Bildes (verschiedene Breiten). Reduziert die Datenübertragung auf öffentlichen Seiten deutlich. Nur abschalten, wenn der ~1s CPU-Aufwand pro Upload unerwünscht ist.',
                        imageVariantsWidths: 'Komma-getrennte Liste der Bildbreiten in Pixel, für die die Mediathek beim Upload eine verkleinerte WebP-Kopie anlegt. Breiten ab der Breite des Bildes selbst werden übersprungen.',
                        imageVariantsWebp: 'Legt die verkleinerten Kopien der Mediathek als WebP an und liefert sie an Browser, die WebP annehmen. Abgeschaltet entstehen keine Kopien und es wird immer das Original geliefert.',
                        backend: {
                            type: 'Welche Backend-Variante für veränderliche Kategorien verwendet wird: LOCAL, S3, SMB oder SFTP. Lokal-gepinnte Kategorien (Dokumente, Föderations-Schlüssel, Karten-Cache) bleiben unabhängig davon immer lokal.',
                            local: {
                                root: 'Wurzelverzeichnis des lokalen Backends. Standard "data". Wird im Docker-Setup typischerweise als Volume auf den Host gemappt.',
                            },
                            smb: {
                                host: 'SMB-Server-Hostname oder IP (z.B. u123456.your-storagebox.de bei Hetzner Storage Box).',
                                port: 'SMB-Port. Standard 445.',
                                share: 'Name der SMB-Freigabe innerhalb des Servers.',
                                domain: 'SMB-Workgroup oder AD-Domain. Bei einfachen NAS/Storage-Boxen oft leer oder "WORKGROUP".',
                                username: 'SMB-Benutzername.',
                                password: 'SMB-Passwort. Über die Admin-Oberfläche gesetzt wird der Wert verschlüsselt zurückgeschrieben.',
                                passwordEnc: 'Das SMB-Passwort in verschlüsselter Form. Ember schreibt es selbst, wenn der Speicher über die Admin-Oberfläche eingerichtet wird; nicht von Hand setzen.',
                                basePath: 'Optionales Unterverzeichnis innerhalb der Freigabe.',
                                seal: 'SMB3-Verschlüsselung (Seal) während der Übertragung. Standard true. Nur bei reinen SMB1-Servern abschalten.',
                                dfs: 'DFS-Verweise (Distributed File System) auflösen. Standard false; nur einschalten, wenn die Freigabe Teil eines DFS-Namespaces ist.',
                            },
                            sftp: {
                                host: 'SFTP-Server-Hostname oder IP.',
                                port: 'SFTP/SSH-Port. Standard 22.',
                                username: 'SFTP-Benutzername.',
                                password: 'SFTP-Passwort (alternativ zu privateKey). Über die Admin-Oberfläche gesetzt wird der Wert verschlüsselt zurückgeschrieben.',
                                passwordEnc: 'Das SFTP-Passwort in verschlüsselter Form. Ember schreibt es selbst, wenn der Speicher über die Admin-Oberfläche eingerichtet wird; nicht von Hand setzen.',
                                privateKey: 'Privater SSH-Schlüssel im PEM-Format (alternativ zu password). Über die Admin-Oberfläche gesetzt wird der Wert verschlüsselt zurückgeschrieben.',
                                privateKeyEnc: 'Der private SSH-Schlüssel in verschlüsselter Form. Ember schreibt ihn selbst, wenn der Speicher über die Admin-Oberfläche eingerichtet wird; nicht von Hand setzen.',
                                knownHostsFingerprint: 'SHA-256-Fingerprint des erwarteten Host-Schlüssels. In der Produktion zwingend zu setzen, um Man-in-the-Middle zu verhindern.',
                                basePath: 'Pfad auf dem SFTP-Server, in dem die Dateien abgelegt werden (z.B. "/ember-data").',
                            },
                            s3: {
                                endpoint: 'S3-Endpoint-URL. Für AWS leer lassen (SDK-Default); für MinIO, Backblaze B2, Hetzner oder Cloudflare R2 die jeweilige Anbieter-URL eintragen.',
                                region: 'S3-Region (z.B. "eu-central-1", "eu-central-003"). Pflicht; muss zum Bucket passen.',
                                bucket: 'Name des Buckets, in dem die Dateien abgelegt werden.',
                                accessKey: 'S3 Access Key ID. Über die Admin-Oberfläche gesetzt wird der Wert verschlüsselt zurückgeschrieben.',
                                accessKeyEnc: 'Die S3 Access Key ID in verschlüsselter Form. Ember schreibt sie selbst, wenn der Speicher über die Admin-Oberfläche eingerichtet wird; nicht von Hand setzen.',
                                secretKey: 'S3 Secret Access Key. Über die Admin-Oberfläche gesetzt wird der Wert verschlüsselt zurückgeschrieben.',
                                secretKeyEnc: 'Der S3 Secret Access Key in verschlüsselter Form. Ember schreibt ihn selbst, wenn der Speicher über die Admin-Oberfläche eingerichtet wird; nicht von Hand setzen.',
                                pathStyle: 'Path-style URLs erzwingen (Bucket-Name im Pfad statt in der Subdomain). Pflicht für MinIO und Backblaze B2, optional bei AWS.',
                                sseAlgorithm: 'Server-Side-Encryption-Algorithmus (z.B. "AES256"). Leer für keine SSE.',
                                basePath: 'Optionales Präfix innerhalb des Buckets. Nützlich, wenn der Bucket mit anderen Anwendungen geteilt wird.',
                            },
                        },
                        credentialEncryptionKey: 'AES-256-Schlüssel (base64) zur Verschlüsselung gespeicherter Geheimnisse: Föderations-Schlüssel der Wachen, wache-eigene Speicher-Anmeldedaten (S3, SMB, SFTP), Postfach-Passwörter und die Siegel-Schlüssel der Wachen samt ihrer Zertifizierungsstelle. Bleibt er leer, erzeugt Ember beim ersten Start einen Schlüssel in data/secrets/encryption.key (nicht in der Datenbank); ein hier gesetzter Wert hat Vorrang. Backup zwingend - bei Verlust sind alle damit verschlüsselten Daten nicht mehr entschlüsselbar.',
                    },
                    metrics: {
                        requestStatsRetentionDays: 'Wie viele Tage einzelne API-Request-Logs aufbewahrt werden. Die Tabelle wächst linear mit dem Traffic - Standard ist 3 Tage.',
                        feedStatsRetentionDays: 'Wie viele Tage die vorab aggregierten Feed-Statistiken aufbewahrt werden. Tabelle ist klein, deshalb längere Aufbewahrung möglich.',
                        trafficEnabled: 'Aktiviert die Erfassung der Wache-Traffic-Zähler. Schalte das nur ab, wenn der Hintergrund-Aufwand auf sehr kleinen Servern stört.',
                        trafficRetentionDays: 'Wie viele Tage die vorab aggregierten Wache-Traffic-Zähler aufbewahrt werden.',
                        trafficFlushIntervalSeconds: 'Wie oft (in Sekunden) die im Speicher gesammelten Traffic-Zähler in die Datenbank geschrieben werden. Kürzer = weniger Verlust bei Crash, mehr DB-Last.',
                        webStatsEnabled: 'Aktiviert die Erfassung der öffentlichen Seitenaufrufe (anonym, keine Cookies, keine IPs gespeichert).',
                        webStatsRetentionDays: 'Wie viele Tage die Seitenaufruf-Statistik aufbewahrt wird. Standard hält ein Jahr.',
                        webStatsFlushIntervalSeconds: 'Wie oft (in Sekunden) die im Speicher gesammelten Seitenaufrufe in die Datenbank geschrieben werden.',
                        problemRetentionDays: 'Wie viele Tage ein Eintrag im Problemprotokoll bleibt, nachdem er zuletzt aufgetreten ist. Standard ist 30 Tage, weniger als ein Tag gilt als ein Tag.',
                    },
                    network: {
                        trustedProxies: 'Komma-getrennte Liste von CIDR-Bereichen der Reverse-Proxies, denen Forwarded-For-Header geglaubt werden darf. Leer = direkter Betrieb ohne Reverse Proxy.',
                        cloudflare: 'Wenn aktiv, wird der CF-Connecting-IP-Header von Cloudflare-Edge-Servern ausgewertet. Nur einschalten, wenn die Instanz wirklich hinter Cloudflare läuft.',
                    },
                    federation: {
                        allowPrivateHosts: 'Erlaubt der Föderation, mit privaten IP-Adressen oder localhost zu reden. Nur für lokale Entwicklung - in der Produktion immer false.',
                    },
                    logging: {
                        databaseEnabled: 'Ob Log-Zeilen zusätzlich in die Datenbank geschrieben werden, damit sie unter Administration im Browser lesbar sind.',
                        databaseLevel: 'Niedrigste Stufe, die in die Datenbank geschrieben wird. Konsole und Datei bekommen weiterhin alles.',
                        retentionDays: 'Wie viele Tage Log in der Datenbank bleibt. Ältere Zeilen werden stündlich gelöscht.',
                    },
                    knowledgeBase: {
                        trashRetentionDays: 'Wie viele Tage ein gelöschter Wiki-Eintrag im Papierkorb bleibt. Zwischen einem Tag und einem Jahr.',
                    },
                    attendance: {
                        freezeAfterDays: 'Wie viele Tage nach dem Termin eine Anwesenheitsliste noch geändert werden kann, bevor sie gesperrt wird.',
                    },
                    updates: {
                        enabled: 'Ob die Instanz bei GitHub nachfragt, ob es eine neuere Version gibt. Aus heißt: keine Anfrage nach außen und kein Hinweis auf neue Versionen.',
                        checkIntervalHours: 'Stunden zwischen zwei Nachfragen. Mindestens eine Stunde, höchstens eine Woche.',
                        repository: 'GitHub-Repository, aus dem die Versionen gelesen werden, als besitzer/name. Nur für eigene Builds aus einem Fork ändern.',
                    },
                    changelog: {
                        announceUpdates: 'Ob Ember nach einem Update eine Meldung in die Neuigkeiten jeder Wache schreibt. Das Änderungsprotokoll bleibt auch ohne lesbar.',
                    },
                    messages: {
                        digestHour: 'Die Stunde des Tages (0 bis 23), zu der die tägliche E-Mail über ungelesene Nachrichten verschickt wird. Sie gilt in der Zeitzone des Servers; das mitgelieferte Image läuft ohne gesetzte Variable TZ in UTC.',
                    },
                    mailImport: {
                        enabled: 'Ob Ember Postfächer der Wachen nach Dokumenten abruft. Aus schaltet den Abruf für die ganze Instanz ab.',
                        minimumIntervalMinutes: 'Kürzester Abrufabstand in Minuten, den eine Wache für ein Postfach einstellen darf. Mindestens 15.',
                        maxAttachmentsPerCycle: 'Wie viele Anhänge ein Abruf eines Postfachs höchstens ablegt. Der Rest folgt beim nächsten Abruf.',
                        timeoutSeconds: 'Wie viele Sekunden auf einen Mailserver gewartet wird, bevor Ember aufgibt.',
                        logRetentionDays: 'Wie viele Tage das Protokoll des Imports aufbewahrt wird.',
                    },
                    documents: {
                        defaultFontDir: 'Verzeichnis, aus dem Ember beim Start die Standardschrift für erstellte Dokumente liest. Ember nimmt die Schriftfamilie, deren normalen Schnitt es dort findet, und druckt darin jeden Text, für den eine Vorlage keine Schrift wählt. Ist das Verzeichnis leer oder fehlt es, druckt Ember in Liberation Sans.',
                    },
                    signing: {
                        timestamps: 'Ob jedes Siegel einen Zeitstempel von einem Zeitstempeldienst bekommt. Der Zeitstempel belegt, wann das Siegel entstanden ist, so dass es niemand nachträglich zurückdatieren kann, auch der Betreiber nicht. Antwortet kein Dienst, wird ohne Zeitstempel gesiegelt statt abgebrochen; ein unterschriebenes Dokument bekommt seinen Zeitstempel dann stündlich nachgereicht, sobald wieder ein Dienst antwortet, als neue Fassung. Aus heißt: keine Anfrage nach außen, die Zeit eines Siegels ist dann nur die Uhr dieses Servers.',
                        archiveTimestamps: 'Ob Ember die Zeitstempel versiegelter Dokumente erneuert, bevor sie ablaufen (PAdES B-LTA). Ein Zeitstempel belegt die Zeit eines Siegels nur, solange die Zertifikate seines Zeitstempeldienstes gültig sind, meist etwa zehn Jahre. Eingeschaltet sucht Ember täglich nach versiegelten Dokumenten, deren neuester Zeitstempel auf einem Zertifikat beruht, das in weniger als einem halben Jahr endet, ergänzt die aktuellen Prüfdaten und einen neuen Zeitstempel über das ganze Dokument und legt das Ergebnis als neue Fassung neben die alte. Jede Erneuerung schickt einen weiteren Hashwert an einen Zeitstempeldienst. Das hilft nur, solange es über die ganze Aufbewahrungszeit der Dokumente weiterläuft, und ist deshalb normal aus. Braucht eingeschaltete Zeitstempel.',
                        timestampUrls: 'Komma-getrennte Liste der Zeitstempeldienste (RFC 3161), die der Reihe nach gefragt werden, bis einer antwortet. Es sind öffentliche Dienste, kostenlos und ohne Konto. Jeder Dienst bekommt nur einen Hashwert, nie das Dokument. Nicht alle stehen auf der Liste vertrauenswürdiger Dienste von Adobe (FreeTSA nicht), daher kann Adobe Reader den Zeitstempel eines späteren Dienstes als nicht geprüft anzeigen; die Zeit belegt er trotzdem. Eine leere Liste schaltet Zeitstempel ab.',
                        timestampRoots: 'Wurzelzertifikate für Zeitstempeldienste, nach der Adresse des Dienstes so geschrieben wie in der Liste oben, jeweils der Pfad zu einer PEM- oder DER-Datei. Ein Zeitstempel zählt nur, wenn er zu der Wurzel führt, die für seinen Dienst hinterlegt ist. Für die vorgegebenen Dienste bringt Ember die Wurzeln mit; ein selbst hinzugefügter Dienst braucht hier einen Eintrag, sonst wird er nie gefragt.',
                    },
                },
                variables: {
                    DEFAULT_FONT_DOWNLOAD: 'Ob der Container die Standardschrift beim Start herunterlädt. Auf false für eine Instanz ohne Internetzugang; dann druckt Ember in Liberation Sans, oder in einer Schrift, die du selbst in das Verzeichnis der Standardschrift legst.',
                    DEFAULT_FONT_URL: 'Adresse des ZIP-Archivs mit der Standardschrift. Nur ändern, wenn das Land Berlin die Datei an eine andere Adresse legt oder du sie selbst bereitstellst.',
                    DEFAULT_FONT_SHA256: 'SHA-256-Prüfsumme, die das Archiv haben muss. Ein Archiv mit einer anderen Prüfsumme wird nicht verwendet. Zusammen mit DEFAULT_FONT_URL ändern, wenn eine neue Version der Schrift erscheint.',
                    LOG_FORMAT: 'Wie das Backend auf die Konsole schreibt: text (lesbare Zeilen, Standard) oder json (ein JSON-Objekt pro Eintrag, der Stacktrace darin). json für Log-Sammler wie Loki, die jede Zeile einzeln nehmen und den Stacktrace sonst von seiner Zeile trennen. Die Logdatei bleibt immer Text.',
                    TYPST_BIN: 'Pfad zur Typst-Programmdatei. Typst wird für den PDF-Export von Protokollen und Berichten verwendet. Im Docker-Container ist es bereits vorinstalliert.',
                    PANDOC_BIN: 'Pfad zur Pandoc-Programmdatei. Pandoc wird für den Import und die Konvertierung von Dokumenten verwendet. Im Docker-Container ist es bereits vorinstalliert.',
                    QPDF_BIN: 'Pfad zur qpdf-Programmdatei. Wird zur verlustfreien Komprimierung von PDF-Uploads verwendet. Im Docker-Container vorinstalliert; wenn nicht vorhanden, wird die PDF-Kompression einfach übersprungen.',
                    CWEBP_BIN: 'Pfad zur cwebp-Programmdatei. Wird verwendet, um Bilder zusätzlich als WebP zu speichern (kleiner und schneller zu laden). Im Docker-Container vorinstalliert.',
                    LIBREOFFICE_BIN: 'Pfad zur LibreOffice-Programmdatei. Wird zur Konvertierung von Präsentationen verwendet. Im Docker-Container vorinstalliert.',
                    NUXT_BACKEND_URL: 'Adresse, unter der der Frontend-Container das Backend erreicht. Darüber laufen /api, die Sitemaps und die auf dem Server gerenderten Seiten. Im Docker-Netzwerk ist das typischerweise http://ember:8080.',
                    NUXT_CSP_MODE: 'Wie die Content Security Policy gesendet wird: enforce blockiert Verstöße, report meldet sie nur in der Browser-Konsole, off sendet keine. Standard enforce. Stell auf report, wenn eingebettete Inhalte blockiert werden.',
                    NUXT_PUBLIC_GOOGLE_SITE_VERIFICATION: 'Bestätigungscode für die Google Search Console. Damit kannst du überprüfen, wie Google deine Seite indexiert. Erhältst du nach der Registrierung bei search.google.com.',
                    NITRO_PORT: 'Der Port, auf dem der Frontend-Container Anfragen entgegennimmt. Wird im Docker-Container automatisch gesetzt.',
                    NITRO_HOST: 'Die Netzwerkadresse, auf der der Frontend-Container lauscht. 0.0.0.0 bedeutet "alle Adressen" - das ist in Docker richtig.',
                    EMBER_TAG: 'Die Version des Docker-Images, die verwendet werden soll. Beispiele: "latest" (neueste stabile Version), "dev" (Entwicklungsversion), "v1.0" (bestimmte Version).',
                    EMBER_HOST: 'Die Domain, unter der Ember erreichbar sein soll (z.B. ember.deine-feuerwehr.de). Wird in den Traefik-Labels für das automatische Routing verwendet.',
                    POSTGRES_DB: 'Der Name der Datenbank im PostgreSQL-Container. Wird beim ersten Start des Containers automatisch erstellt. Muss mit DB_DATABASE übereinstimmen.',
                    POSTGRES_USER: 'Der Benutzername für den PostgreSQL-Container. Wird beim ersten Start erstellt. Muss mit DB_USER übereinstimmen.',
                    POSTGRES_PASSWORD: 'Das Passwort für den PostgreSQL-Container. Muss mit DB_PASSWORD übereinstimmen.',
                },
            },
        },
        dashboard: {
            title: 'Übersicht',
            subtitle: 'Deine persönliche Startseite mit allen wichtigen Infos.',
            whatIs: 'Was ist die Übersicht?',
            whatIsText: 'Die Übersicht ist deine Startseite. Hier siehst du auf einen Blick alles, was gerade wichtig ist - wie ein schwarzes Brett an der Wand, nur digital.',
            whatYouSee: 'Das siehst du hier',
            notifications: 'Benachrichtigungen - Neue Nachrichten, Statusänderungen und andere Hinweise. Du kannst sie als gelesen markieren.',
            exchanges: 'Tausch-Anfragen - Wenn du einen Tausch von Ausrüstung angefragt hast, siehst du hier den aktuellen Status.',
            registrations: 'Meine Anmeldungen - Termine, zu denen du dich angemeldet hast, mit ihrem Status (bestätigt, offen, abgelehnt).',
            finance: 'Finanzen: Ist das Finanz-Modul an, stehen hier deine Beiträge und deine Erstattungen wie unter „Für mich“. Führst du Bücher oder sortierst, '
                + 'steht darüber, wie viele Rechnungen und Erstattungen auf dich warten, mit einem Link zu ihrer Seite.',
            profileIncomplete: 'Profil unvollständig - Wenn Pflichtfelder in deinem Profil fehlen, wirst du hier daran erinnert.',
            onboardingTitle: 'Deine ersten Schritte',
            onboardingText: 'Auf der Startseite steht eine Liste mit Dingen, die du einmal erledigen solltest: '
                + 'Ember kennenlernen, Profil ausfüllen, Benachrichtigungen einstellen, auf einen Termin antworten. '
                + 'Der Rundgang „Ember kennenlernen" zeigt dir die Bereiche, die an deiner Wache eingeschaltet '
                + 'sind und die du öffnen darfst. Die Liste verschwindet, sobald nichts mehr offen ist.',
            onboardingOrder: 'Die Liste zeigt höchstens drei Aufgaben auf einmal. Verwaltest du die Wache, kommen ihre Aufgaben vor deinen eigenen. '
                + 'Manche Aufgaben bauen auf anderen auf: Mitglieder lädst du zum Beispiel erst ein, wenn der '
                + 'Mailversand eingerichtet ist. Eine solche Aufgabe erscheint, sobald die Aufgabe, auf der sie aufbaut, '
                + 'erledigt oder übersprungen ist. Nimmst du eine übersprungene Aufgabe wieder auf, warten die Aufgaben dahinter '
                + 'wieder auf sie. Unter der Liste steht, wie viele Aufgaben noch folgen.',
            onboardingGuide: 'Klickst du auf „Los geht’s", zeigt Ember dir Schritt für Schritt, wo du klicken musst. '
                + 'Die Seite bleibt dabei ganz normal bedienbar, und wenn du zwischendurch woanders hingehst, geht '
                + 'nichts verloren: Das kleine Symbol unten rechts holt den Hinweis zurück.',
            onboardingFinish: 'Ist ein Schritt durch, zeigt Ember das an und bietet dir den Weg zurück zu deiner Liste '
                + 'an. Wenn ein Knopf noch grau ist, zeigt Ember dir das ebenfalls an, statt dich darauf '
                + 'klicken zu lassen.',
            onboardingInstall: 'Bei der Aufgabe „Ember griffbereit halten" bieten manche Browser an, Ember wie eine '
                + 'App zu installieren. Dann steht dort ein Knopf dafür bereit, und Ember öffnet sich danach in '
                + 'einem eigenen Fenster. In allen anderen Browsern legst du dir wie bisher ein Lesezeichen an. '
                + 'Auf iPhone und iPad lohnt sich der Weg über „Teilen“ und „Zum Home-Bildschirm“ doppelt: nur so '
                + 'kommen dort Push-Benachrichtigungen an.',
            onboardingSkip: 'Erledigt ist eine Aufgabe erst, wenn die Sache wirklich getan ist. Wer eine Aufgabe '
                + 'nicht braucht, überspringt sie und kann sie später wieder aufnehmen. Wer sie gar nicht mehr '
                + 'sehen will, verwirft sie unter „Übersprungen": dann verschwindet sie dauerhaft und kommt auch '
                + 'nicht zurück, wenn die Sache später doch erledigt wird.',
            onboardingShared: 'Aufgaben der Wache und der Instanz teilen sich alle, die sie verwalten. Was einer '
                + 'erledigt, ist für alle erledigt, und daneben steht, wer es war.',
            onboardingOtherStations: 'Bist du auf mehreren Wachen, fragt Ember die Schritte, die zeigen, wie Ember '
                + 'funktioniert, nur einmal: Was du auf einer Wache erledigt oder übersprungen hast, gilt auch auf '
                + 'den anderen. Die Profilfragen, die Benachrichtigungen und den Kalender stellst du auf jeder Wache '
                + 'selbst ein.',
            teamManagerExtra: 'Zusätzlich für Team & Verwalter',
            teamManagerExtraText: 'Als Teammitglied oder Verwalter siehst du zusätzlich:',
            managedRegistrations: 'Anmeldungen anderer Mitglieder - Du siehst auch Anmeldungen von Mitgliedern, die du verwaltest.',
            notificationsTitle: 'Benachrichtigungen',
            notificationsBadge: 'Oben in der Seitenleiste siehst du eine kleine rote Zahl - das ist die Anzahl deiner ungelesenen Benachrichtigungen. Sie geht zurück, sobald du eine Benachrichtigung liest, ohne dass du die Seite neu laden musst.',
            notificationsAction: 'Klicke auf eine Benachrichtigung, um sie zu lesen. Mit „Alle gelesen" kannst du alle auf einmal als gelesen markieren.',
            upcomingEventsTitle: 'Kommende Termine',
            upcomingEventsText: 'Hier siehst du die nächsten Termine der kommenden zwei Wochen, jeweils mit der farbigen Kategorie des Termins als Badge. Einmalige Termine stehen hier auch, wenn sie weiter entfernt sind. Abgesagte Termine sind als abgesagt markiert. Klicke auf einen Termin, um die Details zu sehen.',
            upcomingEventsAnswerText: 'Hast du auf einen Termin schon geantwortet, steht deine Antwort daneben; erst wenn noch keine da ist, weist ein Badge darauf hin, dass eine Anmeldung nötig ist. Termine ohne Anmeldung haben einen kleinen Abmelden-Knopf, Termine mit Anmeldung ebenso, solange die Anmeldung offen ist. Wer sich abmeldet, wird nicht mehr an den Anmeldeschluss erinnert. Wer für andere antwortet, wählt vorher aus, für wen die Abmeldung gilt.',
            dummyEventName: 'Übungsabend',
            dummyEventDate: 'Mittwoch, 10.06.2026 · 18:00 – 20:00',
            dummyEventName2: 'Wettkampf Vorbereitung',
            dummyEventDate2: 'Samstag, 13.06.2026 · 10:00 – 14:00',
            tip: 'Schau regelmäßig auf deine Übersicht - so verpasst du keine wichtigen Neuigkeiten oder anstehenden Termine.',
        },
        statistics: {
            title: 'Statistiken',
            subtitle: 'Zahlen und Auswertungen für deine Wache.',
            whatIs: 'Was sind die Statistiken?',
            whatIsText: 'Auf der Statistik-Seite siehst du Auswertungen und Diagramme über deine Wache. Das hilft dir, einen Überblick zu bekommen, wie es läuft.',
            whatShown: 'Was wird angezeigt?',
            membersGroups: 'Mitglieder & Gruppen - Wie viele Mitglieder es gibt und wie sie auf Gruppen verteilt sind.',
            attendanceMonth: 'Anwesenheit nach Monat - Wie oft Leute bei Terminen anwesend waren.',
            sessionsMonth: 'Termine pro Monat - Wie viele Termine in den letzten Monaten stattgefunden haben.',
            inventoryStatus: 'Inventar Status - Wie viel Ausrüstung zugewiesen, verfügbar, verloren oder gerade nicht auf der Wache ist, etwa verliehen, unterwegs oder beim Träger. Ein verlorener Gegenstand zählt nur als verloren.',
            eventRegistrations: 'Anmeldungen - Wie viele Anmeldungen bestätigt, offen oder abgelehnt sind.',
            howToReadTitle: 'So liest du die Diagramme',
            howToReadText: 'Ein Balkendiagramm zeigt dir Zahlen als Balken nebeneinander. Je höher der Balken, desto größer die Zahl.',
            howToReadText2: 'Ein Kreisdiagramm zeigt dir, wie sich etwas aufteilt. Jedes Tortenstück steht für einen Anteil. Das größte Stück ist der häufigste Wert.',
            howToReadText3: 'Ein Liniendiagramm zeigt dir, wie sich eine Zahl über die Zeit verändert. Steigt die Linie, wurde es mehr. Fällt sie, wurde es weniger.',
            tip: 'Diese Seite ist nur für Teammitglieder sichtbar. Wenn du sie nicht siehst, hast du keine Team-Rolle.',
        },
        requirements: {
            title: 'Aufgaben',
            subtitle: 'Offene Aufgaben, die du erledigen solltest.',
            whatIs: 'Was sind Aufgaben?',
            whatIsText: 'Auf dieser Seite siehst du, ob es noch etwas gibt, das du erledigen solltest - zum Beispiel eine Umfrage ausfüllen, einen Test machen oder dein Profil vervollständigen.',
            types: 'Welche Aufgaben gibt es?',
            profileText: 'Profil vervollständigen - Wenn Pflichtfelder in deinem Profil fehlen, wirst du hier daran erinnert.',
            formsText: 'Umfragen ausfüllen - Manche Umfragen sind Pflicht und müssen von dir ausgefüllt werden.',
            quizzesText: 'Tests absolvieren - Bestimmte Tests müssen bestanden werden.',
            registrationsText: 'Anmeldungen aktualisieren - Bekommt ein Termin nach deiner Anmeldung eine neue Pflichtfrage, '
                + 'erinnert dich diese Seite daran, die Antwort nachzureichen. Als Erziehungsberechtigter siehst du hier auch '
                + 'die Anmeldungen der Mitglieder, für die du antwortest.',
            tip: 'Wenn alles erledigt ist, siehst du eine Bestätigung. Die Seite erscheint auch direkt nach dem Login, wenn es offene Aufgaben gibt.',
            exampleForm: 'Sicherheitsunterweisung',
            exampleQuiz: 'Grundwissen Brandschutz',
            exampleEvent: 'Sommerfest',
            exampleEventText: 'Der Termin am 15.08.2026 stellt eine neue Frage. Deine Anmeldung braucht dafür noch eine Antwort.',
            signaturesText: 'Dokumente unterschreiben - Wartet ein Dokument auf deine Unterschrift, führt dich die Karte direkt '
                + 'zum Unterschreiben. Als Erziehungsberechtigter siehst du hier auch die Dokumente der Mitglieder, für die du '
                + 'unterschreibst oder die über dein Konto unterschreiben. Warten mehrere, unterschreibst du sie mit '
                + '„Alle auf einmal unterschreiben" in einem Durchgang und bestätigst nur einmal.',
            exampleSignature: 'Einverständnis Zeltlager',
        },
        signing: {
            title: 'Unterschreiben',
            subtitle: 'Alles, was auf deine Unterschrift wartet, in kleinen Schritten und mit einer Bestätigung.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Hier unterschreibst du Dokumente, die die Wache für dich oder für ein Kind in deiner Obhut erstellt hat. '
                + 'Alles, was gerade auf dich wartet, machst du in einem Durchgang: für dich, für jedes Kind und für ein Kind, das selbst unterschreibt.',
            reachText: 'Du kommst über die offenen Aufgaben hierher, nach der Anmeldung zu einem Termin, oder über einen Link aus einer E-Mail.',
            steps: 'Die Schritte',
            stepOverview: '1. Übersicht - Du siehst, welche Unterschriften noch fehlen, sortiert nach Dokument. Alle sind ausgewählt. Willst du eine später machen, nimm den Haken weg. Dann tippe auf „Los geht\'s“.',
            stepDocument: '2. Ein Dokument nach dem anderen - Du liest das Dokument. Darunter steht, wer unterschreibt und in welchem Feld. Mit der Lupe unter dem Dokument vergrößerst du es. Setze den Haken, wenn du zustimmst. Fragt das Dokument etwas, etwa eine Telefonnummer, trägst du es hier ein.',
            stepPicture: '3. Deine Unterschrift - So sieht deine Unterschrift im Dokument aus. Du kannst sie neu zeichnen. Unterschreibt ein Kind selbst, zeichnet es seine Unterschrift auf einem eigenen Schritt.',
            stepCheck: '4. Prüfen - Du siehst noch einmal alles, was du jetzt unterschreibst.',
            stepConfirm: '5. Bestätigen - Ein Schritt bestätigt alles auf einmal: mit deinem Passkey, mit dem Code aus der Authenticator-App oder mit deinem Passwort, je nachdem, was dein Konto hat.',
            stepDone: '6. Fertig - Alles ist unterschrieben. Du bekommst eine Kopie per E-Mail.',
            stepBack: 'Mit „Zurück“ kommst du jederzeit einen Schritt zurück. Was du angekreuzt oder eingetragen hast, bleibt dabei erhalten.',
            exampleFillIn: 'Telefon im Notfall',
            exampleTitle: 'Fotoerlaubnis Bürgerfest',
            exampleChild: 'Ben Beispiel',
            exampleGuardian: 'Jana Beispiel',
            exampleStatement: 'Ich bin erziehungsberechtigt und erlaube Fotos von Ben beim Bürgerfest.',
            proofs: 'Wie bestätige ich?',
            proofsBound: 'Am besten mit einem Passkey oder Sicherheitsschlüssel. Er bindet die Bestätigung an genau diese Dokumente.',
            proofsUnbound: 'Ohne Passkey geht es mit dem Code aus deiner Authenticator-App. Hat dein Konto keinen zweiten Faktor, '
                + 'reicht dein Passwort. Beides wird festgehalten, ist aber nicht an die Dokumente selbst gebunden.',
            proofsNever: 'Backup-Codes und die Bestätigung auf einem anderen Gerät gelten beim Unterschreiben nicht, denn das andere Gerät zeigt die Dokumente nicht.',
            forOthers: 'Für Kinder unterschreiben',
            forOthersGuardian: 'Als erziehungsberechtigte Person unterschreibst du in deinem eigenen Feld für das Kind.',
            forOthersThrough: 'Hat ein Kind kein eigenes Konto, unterschreibt es sein eigenes Feld über dein Konto: Gib ihm das Gerät zum Lesen und Ankreuzen. Danach bestätigst du.',
            forOthersMark: 'Das Kind zeichnet seine Unterschrift dabei selbst. Deine gespeicherte Unterschrift kommt nie in sein Feld.',
            mail: 'Erinnerungen und deine Kopie',
            procedure: 'Dokumente aus Abläufen',
            procedureText: 'Manche Dokumente gehören zu einem Ablauf, etwa der Aufnahmeantrag beim Eintritt. Dann steht der Name des Ablaufs in der Anfrage, in der Mail und bei deinen offenen Unterschriften. Ist der Ablauf in zwei Tagen fällig, bekommst du noch eine Erinnerung. Sobald alles unterschrieben ist, geht es im Ablauf von selbst weiter.',
            mailReminder: 'Bittet die Wache um deine Unterschrift, bekommst du eine Benachrichtigung und eine E-Mail. Fehlt die Unterschrift nach einer Woche noch, '
                + 'erinnert Ember dich, und danach jede Woche, höchstens dreimal.',
            mailCopy: 'Sobald ein Dokument mit deiner Unterschrift versiegelt ist, bekommst du eine E-Mail als eigene Kopie, mit Links zum Dokument und zu seinem Signaturnachweis. '
                + 'Das PDF hängt nur an, wenn die Vorlage es erlaubt, sonst liegt es in Ember bei deinen Dokumenten.',
            withdraw: 'Unterschrift widerrufen',
            withdrawText: 'Eine Unterschrift lässt sich zurücknehmen: beim Dokument unter „Meine Dokumente" oder auf der Terminseite mit „Unterschrift widerrufen". '
                + 'Das können die Person, um die es geht, ihre Erziehungsberechtigten und alle, die selbst ein Feld unterschrieben haben. Ein Grund ist freiwillig.',
            withdrawRecord: 'Die unterschriebene Fassung bleibt als Nachweis erhalten. Der Widerruf kommt in eine neue versiegelte Fassung, deren Signaturnachweis zeigt, wer wann widerrufen hat. '
                + 'Wer die Unterschrift angefragt hat oder den Termin betreut, wird benachrichtigt. Verlangt ein Termin das Dokument, wird die Unterschrift neu angefragt.',
            access: 'Mit Tastatur und Screenreader',
            accessText: 'Jeder Schritt hat eine eigene Überschrift, auf die der Fokus springt, und ist mit der Tastatur erreichbar. Angesagt wird, bei welchem Schritt du bist. '
                + 'Die Vorschau eines Dokuments ist ein Bild, deshalb gibt es daneben Speichern und Öffnen im PDF-Betrachter, wo ein Screenreader den Text vorlesen kann.',
            tip: 'Die Bestätigung bleibt fünf Minuten gültig. Dauert es länger oder war ein Code falsch, gibst du sie einfach noch einmal ein.',
        },
        witnessSigning: {
            title: 'Unterschriften vor Ort',
            subtitle: 'Andere unterschreiben auf deinem Gerät, du bestätigst als Zeugin oder Zeuge.',
            whatIs: 'Wofür ist das?',
            whatIsText: 'Viele Probemitglieder und Kinder haben kein eigenes Konto. Mit dieser Seite sammelst du ihre Unterschriften direkt vor Ort, etwa die Fotoerlaubnis am Übungsabend. '
                + 'Die Person unterschreibt auf deinem Tablet oder Handy. Danach bestätigst du mit deinem eigenen Konto, dass sie vor dir unterschrieben hat.',
            who: 'Wer darf das?',
            whoText: 'Du brauchst die Berechtigung „Unterschriften vor Ort sammeln“. Du sammelst Unterschriften von Mitgliedern und Probemitgliedern deiner Wache. '
                + 'Deine eigene Unterschrift und Felder, die du selbst unterschreiben würdest, kannst du nicht bezeugen.',
            reachText: 'Die Wache kann eingrenzen, von wem gesammelt werden darf, zum Beispiel nur von Probemitgliedern oder von einer Gruppe. '
                + 'Das stellt ein, wer Mitglieder verwaltet: in den Berechtigungen direkt unter „Unterschriften vor Ort sammeln“. Die Auswahl gilt für alle, die die Berechtigung haben. Ohne Auswahl geht es bei allen Mitgliedern und Probemitgliedern.',
            steps: 'Die Schritte',
            stepPerson: '1. Person wählen - „Offen“ zeigt, bei wem gerade eine Unterschrift wartet, mit der Zahl und den Dokumenten. Unter „Alle“ stehen alle, von denen du sammeln darfst. Die Liste lässt sich durchsuchen, sortieren und nach Mitgliedstyp oder Gruppe filtern.',
            stepDocument: '2. Dokument wählen - Du siehst die offenen Unterschriften dieser Person. Oder du erstellst ein neues Dokument aus einer Vorlage, das gleich unterschrieben wird. Angeboten werden nur Vorlagen, die für diese Person gedacht sind. Darf jede erziehungsberechtigte Person unterschreiben, wählst du, wer gerade da ist.',
            stepHandOver: '3. Gerät übergeben - Gib das Gerät der Person. Sie liest das Dokument, setzt den Haken, trägt ein, was das Dokument fragt, und zeichnet ihre Unterschrift. Ihr Name steht unter dem Feld.',
            stepTakeBack: '4. Zurücknehmen und bestätigen - Die Person gibt dir das Gerät zurück. Du bestätigst mit deinem Passkey, deinem Code oder deinem Passwort, dass sie vor dir unterschrieben hat. Fehlt auf dem Dokument noch eine Unterschrift, etwa die eines Elternteils nach der des Kindes, geht es mit „Jetzt unterschreibt …“ gleich damit weiter.',
            handedOver: 'Solange die Person das Gerät hat, bleiben Seitenleiste und Kopfzeile sichtbar, lassen sich aber nicht bedienen. Menü, Suche und deine eigenen Daten sind gesperrt, bis du das Gerät zurück hast. Möchte die Person nicht unterschreiben, gibt sie das Gerät einfach zurück.',
            where: 'Wo landet das Dokument?',
            whereText: 'Das unterschriebene Dokument liegt nur bei der Person, die unterschrieben hat, und bei ihren Erziehungsberechtigten. Die Kopie per E-Mail geht an sie, nicht an dich. In deinen eigenen Dokumenten taucht es nicht auf.',
            evidence: 'Was steht im Nachweis?',
            evidenceText: 'Der Signaturnachweis nennt die Person als die, die unterschrieben hat, und dich als Zeugin oder Zeuge mit deiner Bestätigung. Auch die Prüfseite für Dokumente zeigt das so an.',
            fromTile: 'Vom Dokument aus',
            fromTileText: 'Bei einem Dokument mit offener Unterschrift steht unter dem Feld „Vor Ort unterschreiben lassen“. Damit kommst du direkt zum Übergeben. '
                + 'Auch direkt nach dem Erstellen eines Dokuments auf der Seite eines Mitglieds bietet der Schritt „Unterschriften anfordern“ '
                + '„Vor Ort unterschreiben lassen“ an: Dann wird niemand benachrichtigt, und es geht gleich mit dem ersten Feld weiter.',
            tip: 'Halte das Gerät erst zurück, wenn die Person fertig ist. Deine Bestätigung bleibt fünf Minuten gültig.',
        },
        newsList: {
            federatedTitle: 'Neuigkeiten von Partnerwachen',
        },
        newsDetail: {
            title: 'Neuigkeit lesen',
            subtitle: 'Der ganze Beitrag mit Kommentaren.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier steht eine einzelne Neuigkeit in voller Länge: wer sie geschrieben hat, wann sie erschienen ist, der ganze Text und darunter alle Kommentare.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Lies den Beitrag. Bilder und Links im Text kannst du anklicken.',
            howToStep2: 'Schreib unten einen Kommentar oder antworte auf einen bestehenden.',
            howToStep3: 'Der Pfeil ganz oben bringt dich zurück zur Liste.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Oben das Bild und der Name der schreibenden Person, daneben Titel und Datum. Rechts stehen die Schaltflächen für Verwalter.',
            lockTitle: 'Das Schloss am Titel',
            lockText: 'Ein kleines Schloss neben dem Titel heißt: Der Beitrag ist nicht für alle sichtbar, sondern nur für bestimmte Gruppen oder Mitgliedstypen.',
            commentsTitle: 'Kommentare',
            commentsText: 'Unter dem Beitrag kannst du mitreden. Erwähnst du jemanden, bekommt diese Person eine Benachrichtigung. Kommst du über eine Benachrichtigung her, springt die Seite direkt zum passenden Kommentar. Deine eigenen Kommentare kannst du ändern und löschen, und wer Neuigkeiten verwaltet, kann auch die Kommentare anderer löschen.',
            managerTitle: 'Für Verwalter',
            managerText: 'Mit dem Stift bearbeitest du den Beitrag, mit dem Papierkorb löschst du ihn - dabei fragt die Seite noch einmal nach. Daneben steht, wie oft der Beitrag gelesen wurde.',
            tip: 'Die Zahl der Aufrufe ist ein guter Hinweis darauf, ob eine Ankündigung wirklich angekommen ist.',
        },
        absences: {
            title: 'Abwesenheit',
            subtitle: 'Abwesenheiten eintragen und verwalten.',
            whatIs: 'Was sind Abwesenheiten?',
            whatIsText: 'Wenn du eine Zeit lang nicht da sein kannst - zum Beispiel wegen Urlaub, Krankheit oder anderer Gründe - kannst du das hier eintragen. So wissen die Verwalter Bescheid und du wirst bei Terminen als abwesend geführt.',
            howTo: 'Abwesenheit eintragen',
            fromTo: 'Wähle Von und Bis - den Zeitraum deiner Abwesenheit.',
            reason: 'Gib optional einen Grund an.',
            forOthers: 'Wenn du ein Erziehungsberechtigter bist, kannst du auch für andere Mitglieder Abwesenheiten eintragen.',
            statusTitle: 'Status',
            statusActive: 'Aktiv - Du bist gerade abwesend.',
            statusUpcoming: 'Geplant - Die Abwesenheit liegt in der Zukunft.',
            statusExpired: 'Abgelaufen - Die Abwesenheit ist vorbei.',
            tip: 'Trage deine Abwesenheit rechtzeitig ein, damit die Anwesenheitsplanung stimmt.',
        },
        managed: {
            title: 'Verwaltete Profile',
            subtitle: 'Profile deiner zugewiesenen Mitglieder bearbeiten.',
            whatIs: 'Was sind verwaltete Profile?',
            whatIsText: 'Wenn du als Erziehungsberechtigter eingetragen bist, kannst du bestimmte Mitglieder verwalten - zum Beispiel Kinder, die kein eigenes Konto haben. Hier siehst du die Profile dieser Mitglieder und kannst ihre Daten bearbeiten.',
            howTo: 'So funktioniert es',
            step1: 'Wähle oben ein Mitglied aus der Liste aus.',
            step2: 'Du siehst dann die Profilfelder dieses Mitglieds.',
            step3: 'Ändere die Felder und klicke auf Speichern.',
            accessTitle: 'Zugang für das Mitglied',
            accessText: 'Unter „Zugang" legst du fest, unter welcher E-Mail-Adresse dein Kind erreichbar ist. '
                + 'Die Änderung gilt sofort, offene Anmeldungen des Mitglieds werden dabei beendet; war schon '
                + 'eine Adresse hinterlegt, gehen an die alte und die neue Adresse Hinweise raus.',
            accessUsernameText: 'Statt einer E-Mail-Adresse kannst du deinem Kind auch einen Benutzernamen geben. '
                + 'Damit meldet es sich an, ganz ohne eigene Adresse, und alles, was Ember sonst an dein Kind '
                + 'schreiben würde, geht an dich: auch die Einladung, ein Passwort zu setzen. Wer eine eigene '
                + 'Adresse hat, kann zusätzlich einen Benutzernamen bekommen und sich mit beidem anmelden.',
            accessLoginText: 'Der Schalter „Anmeldung erlauben" entscheidet, ob dein Kind sich selbst anmelden '
                + 'darf; ohne hinterlegte Adresse bleibt er gesperrt. Beim Ausschalten enden alle offenen '
                + 'Sitzungen sofort. Dein Kind wird in beiden Fällen per E-Mail informiert, allerdings erst '
                + 'ein paar Minuten später: Schaltest du versehentlich um und gleich wieder zurück, geht gar '
                + 'keine Nachricht raus. Hat es noch kein Passwort, bekommt es statt des Hinweises die '
                + 'Einladung, eines zu setzen.',
            accessPasswordText: 'Hat dein Kind keine eigene E-Mail-Adresse, kannst du sein Passwort direkt hier '
                + 'setzen, statt auf die Einladung in deinem Postfach zu warten. Gib es deinem Kind zusammen '
                + 'mit dem Benutzernamen weiter. Es gelten dieselben Passwortregeln wie für dich, und offene '
                + 'Anmeldungen des Mitglieds enden dabei. Sobald dein Kind eine eigene Adresse hat, verschwindet '
                + 'das Feld: Dann führt der Weg über die Einladung, die an diese Adresse geht.',
            accessMessagesText: 'Der Schalter „Nachrichten erlauben" entscheidet, ob dein Kind Nachrichten schreiben '
                + 'und bekommen darf. Solange er aus ist, sieht dein Kind keine Nachrichten, und niemand kann ihm '
                + 'schreiben. Der Schalter gilt für das Konto, also für alle Wachen deines Kindes. Schaltest du ihn '
                + 'wieder aus, verschwinden die Unterhaltungen. Gelöscht wird dabei nichts.',
            tip: 'Diese Seite ist nur sichtbar, wenn du als Erziehungsberechtigter zugewiesen bist. Wenn du sie nicht siehst, ist dir kein Mitglied zugeordnet.',
        },
        messages: {
            title: 'Nachrichten',
            subtitle: 'Direkt und in Gruppen schreiben, mit Leuten aus deinen Wachen.',
            whatIs: 'Was sind Nachrichten?',
            whatIsText: 'Mit Nachrichten schreibst du anderen direkt, ganz ohne E-Mail. Du schreibst einer Person oder mehreren in einer Gruppe. Deine Nachrichten gehören dir und nicht einer Wache. Du siehst sie also immer, egal welche Wache gerade ausgewählt ist.',
            whoText: 'Schreiben kannst du allen, die mit dir in mindestens einer Wache sind. Leuten aus Partnerwachen kannst du nicht schreiben. Im Kurzprofil eines Mitglieds deiner Wache bringt dich „Nachricht" direkt in die Unterhaltung mit der Person.',
            howTo: 'So schreibst du eine Nachricht',
            step1: 'Klicke oben rechts auf die Sprechblasen. Die rote Zahl daneben zeigt, wie viele Nachrichten noch ungelesen sind.',
            step2: 'Klicke über der Liste auf den Stift und such die Person mit ihrem Namen.',
            step3: 'Wähle eine Person für eine direkte Nachricht oder mehrere für eine Gruppe. Einer Gruppe kannst du einen Namen geben.',
            step4: 'Schreib unten in das Feld. Enter schickt die Nachricht ab, Umschalt und Enter macht eine neue Zeile.',
            listTitle: 'Deine Unterhaltungen',
            listText: 'Links stehen alle deine Unterhaltungen, die neueste oben. Du siehst, mit wem du schreibst, den Anfang der letzten Nachricht und wann sie kam. Eine stumm geschaltete Unterhaltung ist grau.',
            conversationTitle: 'Eine Unterhaltung',
            conversationText: 'Rechts steht die geöffnete Unterhaltung. Schreibt jemand mehrere Nachrichten kurz hintereinander, stehen sie ohne neuen Namen untereinander. Die rote Linie „Neu" zeigt, ab wo du noch nicht gelesen hast. Neue Nachrichten erscheinen von selbst. Ein Klick auf einen Namen oder ein Bild öffnet das Kurzprofil der Person, für jede Wache, die ihr teilt.',
            actionsTitle: 'Antworten, ändern und löschen',
            actionsText: 'Fährst du mit der Maus über eine Nachricht, erscheint diese Leiste. Damit antwortest du auf die Nachricht. Deine eigenen Nachrichten änderst oder löschst du hier. Ist das Feld leer, holt die Pfeiltaste nach oben deine letzte Nachricht zum Ändern.',
            reactionsText: 'Mit den sechs Emoji vorne in der Leiste reagierst du schnell. Der Smiley öffnet alle Emoji mit einer Suche. Unter der Nachricht steht dann jedes Emoji mit einer Zahl. Ein Klick darauf reagiert mit oder nimmt deine Reaktion zurück.',
            phoneText: 'Auf dem Handy ist die Liste die ganze Seite. Tippst du auf eine Unterhaltung, öffnet sie sich, und der Pfeil oben links führt zurück. Hältst du den Finger kurz auf eine Nachricht, erscheinen dieselben Aktionen als Menü.',
            groupsTitle: 'Gruppen',
            groupsText: "In eine Gruppe passen bis zu 25 Personen. Alle in der Gruppe können weitere Leute hinzufügen, denen sie selbst schreiben dürfen. Wer neu dazukommt, sieht auch die älteren Nachrichten. Mit dem Zeichen {'@'} erwähnst du jemanden aus der Gruppe, und die Person sieht das hervorgehoben.",
            ownerText: 'Wer die Gruppe startet, leitet sie. Nur diese Person benennt die Gruppe um und entfernt Leute. Verlässt sie die Gruppe, übernimmt die Person, die am längsten dabei ist. Solche Änderungen stehen als kleine graue Zeilen in der Unterhaltung.',
            quietTitle: 'Stummschalten, E-Mail und Blockieren',
            muteText: 'Über das Menü oben rechts in einer Unterhaltung schaltest du sie stumm. Dann zählt sie nicht mehr in der roten Zahl, und du bekommst keine E-Mail dazu.',
            mailText: 'Einmal am Tag bekommst du eine E-Mail mit allem, was seit der letzten E-Mail neu und noch ungelesen ist, mit den ersten Zeilen jeder Unterhaltung. Aus Wachenchats kommen nur Nachrichten, die dich erwähnen, oder alle, wenn du das so einstellst. Ist nichts Neues da, kommt keine E-Mail. Über das Zahnrad über der Liste schaltest du sie ab oder wählst, was aus Wachenchats hineinkommt.',
            blockText: 'Willst du von jemandem nichts mehr lesen, blockierst du die Person. Das geht über das Menü einer direkten Unterhaltung oder an einer ihrer Nachrichten. Die Person erfährt davon nichts. Über das Zahnrad hebst du eine Blockierung wieder auf.',
            privacyTitle: 'Was du wissen solltest',
            noReportText: 'In direkten Unterhaltungen und Gruppen ist keine Wache zuständig, deshalb liest dort auch niemand von einer Wache mit, und melden kann man nichts. Wenn dich jemand bedrängt, blockiere die Person und sprich mit jemandem, dem du vertraust.',
            stationTitle: 'Wachenchats',
            stationText: 'Ein Wachenchat gehört der Wache. Sie eröffnet ihn für alle oder für die, die sie auswählt, und wer dazugehört, ist automatisch dabei. In der Liste erkennst du ihn am Bild der Wache und an „Wachenchat". Über „Wachenchats" über der Liste siehst du nur diese Chats.',
            stationMembersText: 'Die Mitgliederliste eines Wachenchats kannst du nur ansehen. Namen stehen dort und an den Nachrichten in der Farbe ihrer Gruppe und mit ihrem Tag, so wie die Wache sie zeigt. Erziehungsberechtigte sind dort mit dem Namen der Person markiert, für die sie dabei sind. Verlassen kannst du den Chat nicht, aber stummschalten. Ein geschlossener Chat bleibt lesbar, nimmt aber nichts Neues mehr an.',
            stationReportText: 'An einer fremden Nachricht im Wachenchat findest du „Melden". Die Meldung geht an die, die die Chats moderieren. Sie können eine Nachricht für die Wache entfernen, dann steht dort für alle „Von der Wache entfernt".',
            noEncryptionText: 'Nachrichten sind nicht Ende-zu-Ende-verschlüsselt. Das heißt: Sie liegen lesbar auf dem Server, wie alles andere in Ember auch. Schreib deshalb keine Passwörter oder Geheimnisse in eine Nachricht.',
            tip: 'Hat ein Kind Erziehungsberechtigte, sieht es Nachrichten erst, wenn eine erziehungsberechtigte Person sie bei „Verwaltete Profile" erlaubt.',
            example: {
                readerFirst: 'Max',
                readerLast: 'Mustermann',
                lenaFirst: 'Lena',
                lenaLast: 'Weber',
                tomFirst: 'Tom',
                tomLast: 'Müller',
                question: 'Kommst du am Samstag zur Übung?',
                followUp: 'Ich könnte dich mitnehmen.',
                answer: 'Gern, danke! Ich bin um zehn bei dir.',
                groupName: 'Jugendgruppe',
                groupLine: 'Denkt an die Jacken!',
                stationChatName: 'Ganze Wache',
                stationName: 'Wache Nord',
                stationLine: 'Am Freitag ist Fahrzeugpflege.',
            },
        },
        stationChats: {
            title: 'Wachenchats',
            subtitle: 'Chats für die ganze Wache oder für ausgewählte Leute eröffnen und betreuen.',
            whatIs: 'Was sind Wachenchats?',
            whatIsText: 'Ein Wachenchat ist ein Chat, der der Wache gehört. Du eröffnest ihn für alle Mitglieder der Wache oder für die, die du auswählst: nach Mitgliedsart, Gruppe oder Tag. Die Mitglieder finden ihn bei ihren Nachrichten, mit dem Bild der Wache.',
            membersText: 'Wer im Chat ist, musst du nicht pflegen. Kommt jemand in die Gruppe, bekommt den Tag oder kommt zur Wache, ist die Person dabei. Geht jemand, ist sie draußen. Leute auf Probe sind nur dabei, wenn deine Auswahl sie nennt. Kinder sind erst dabei, wenn eine erziehungsberechtigte Person Nachrichten erlaubt hat.',
            howTo: 'So eröffnest du einen Chat',
            step1: 'Klicke auf „Chat eröffnen".',
            step2: 'Gib dem Chat einen Namen und wähle, für wen er ist. Du wählst so aus wie bei einem Termin. Mit „oder" kommen etwa die Jugendgruppe und der Tag ihrer Leitung zusammen in einen Chat. Wählst du niemanden, ist der Chat für die ganze Wache ohne die Leute auf Probe. Du kannst für dieselben Leute auch mehrere Chats eröffnen.',
            step3: 'Entscheide, ob auch die Erziehungsberechtigten dabei sind. Dann klicke auf „Eröffnen".',
            listTitle: 'Die Chats der Wache',
            listText: 'Hier stehen alle Chats, die offenen zuerst. Unter dem Namen steht „Für:" mit der Zielgruppe und wie viele dabei sind. Mit „Bearbeiten" änderst du Namen, Zielgruppe und Erziehungsberechtigte, auch bei einem geschlossenen Chat. Ein geschlossener Chat trägt das Datum, seit dem er zu ist.',
            guardiansTitle: 'Erziehungsberechtigte aufnehmen',
            guardiansText: 'Den Schalter gibt es für jeden Chat, auch für einen für die ganze Wache. Ist er an, sind die Erziehungsberechtigten der Mitglieder ebenfalls im Chat. Sie lesen und schreiben wie alle anderen. Das gilt auch, wenn ihr Kind selbst noch keine Nachrichten hat. In der Mitgliederliste steht bei ihnen, für wen sie dabei sind.',
            closeTitle: 'Schließen und betreuen',
            closeText: 'Schließt du einen Chat, bleibt er für alle lesbar, nimmt aber nichts Neues mehr an. Mit „Wieder öffnen" geht er wieder auf. Wird eine Gruppe oder ein Tag aus seiner Zielgruppe gelöscht, oder ist niemand der einzeln Ausgewählten mehr da, schließt sich der Chat von selbst und zeigt das an. Gib ihm dann mit „Bearbeiten" eine neue Zielgruppe, danach lässt er sich wieder öffnen. Private Tags stehen nicht zur Auswahl, denn der Chat zeigt, wer dabei ist.',
            moderateText: 'Mit der Berechtigung „Chats moderieren" kannst du in jedem Chat, in dem du bist, jede Nachricht für die Wache entfernen. Gemeldete Nachrichten findest du unter „Gemeldete Nachrichten".',
            tip: 'Chats anlegen, ändern und schließen erlaubt die Berechtigung „Chats bearbeiten". „Wachenchats verwalten" umfasst sie und „Chats moderieren".',
            example: {
                youth: 'Jugendgruppe',
                youthLeaders: 'Jugendleitung',
                exercise: 'Übungsabend',
                oldGroup: 'Bambini 2025',
            },
        },
        messageReports: {
            title: 'Gemeldete Nachrichten',
            subtitle: 'Nachrichten aus den Wachenchats ansehen, die jemand gemeldet hat.',
            whatIs: 'Was steht hier?',
            whatIsText: 'Mitglieder können in einem Wachenchat eine fremde Nachricht melden. Hier siehst du jede offene Meldung, die älteste zuerst. Private Unterhaltungen gehören keiner Wache und landen nie hier.',
            notifyText: 'Zu jeder neuen Meldung bekommst du eine Benachrichtigung. Wer selbst meldet, bekommt keine für die eigene Meldung.',
            howTo: 'Eine Meldung ansehen',
            howToText: 'Oben stehen der Chat, wer gemeldet hat und wann, und der Grund, falls einer angegeben wurde. Darunter steht die Nachricht so, wie sie beim Melden lautete. Im Verlauf siehst du, was davor und danach geschrieben wurde. Die gemeldete Nachricht ist dort markiert, auch wenn sie inzwischen geändert wurde.',
            decideTitle: 'Entscheiden',
            removeText: '„Für die Wache entfernen" fragt noch einmal nach und entfernt die Nachricht dann. Für alle steht dort „Von der Wache entfernt". Wer sie entfernt hat, sehen nur die, die die Chats moderieren.',
            dismissText: '„Meldung verwerfen" lässt die Nachricht stehen. Beides erledigt alle offenen Meldungen zu dieser Nachricht. Löscht die schreibende Person ihre Nachricht selbst, verschwindet die Meldung auch.',
            emptyTitle: 'Keine Meldungen',
            tip: 'Dafür brauchst du die Berechtigung „Chats moderieren". „Wachenchats verwalten" enthält sie.',
            example: {
                reporterLast: 'Becker',
                beforeLast: 'Wagner',
                authorLast: 'Schmidt',
                chat: 'Ganze Wache',
                reporter: 'Julia',
                reason: 'Das ist beleidigend.',
                reported: 'Ihr seid alle zu langsam.',
                before: 'Paul',
                author: 'Kevin',
                beforeText: 'Wer kommt morgen zur Übung?',
                changed: 'Ich komme.',
                afterText: 'Bitte freundlich bleiben.',
            },
        },
        settings: {
            title: 'Einstellungen',
            subtitle: 'Benachrichtigungen und persönliche Voreinstellungen.',
            storageTitle: 'Speicherung im Browser',
            storageText: 'Unter „Konto → Daten & Konto" legst du fest, was diese Anwendung auf deinem Gerät '
                + 'ablegen darf. Technisch erforderliche Werte gehören zur Anmeldung und lassen sich nicht '
                + 'abwählen. Die beiden übrigen Gruppen - Werte einzelner Funktionen und Einstellungen der '
                + 'Ansicht - schaltest du einzeln. Nimmst du eine Gruppe zurück, werden ihre Werte sofort '
                + 'gelöscht; die Anwendung startet dann wieder mit ihren Vorgaben. Welche Werte in welcher '
                + 'Gruppe stehen, listet die Datenschutzerklärung vollständig auf. Hast du die Speicherung '
                + 'abgelehnt, bringt „Entscheidung ändern" auf der Anmeldeseite die Auswahl zurück.',
            themeTitle: 'Erscheinungsbild',
            themeText: 'Hier kannst du dein Farbschema und den Modus (Hell/Dunkel) anpassen. Wenn die Wache es erlaubt, kannst du ein eigenes Farbschema wählen. Andernfalls siehst du eine Hinweismeldung.',
            sidebarTitle: 'Seitenleiste',
            sidebarText: 'Unter „Konto → Erscheinungsbild" legst du fest, wie die Seitenleiste ihre Bereiche zeigt. '
                + 'Normalerweise öffnet ein Bereich an Stelle der Liste, „Alle Bereiche" führt zurück. Mit „Alle '
                + 'Bereiche auf einmal zeigen" stehen alle Bereiche untereinander und klappen an Ort und Stelle auf, '
                + 'der Bereich der geöffneten Seite von selbst. Die Einstellung gehört zu deinem Konto und gilt auf '
                + 'allen Geräten.',
            emailTitle: 'E-Mail-Benachrichtigungen',
            emailText: 'Hier kannst du festlegen, ob du E-Mails von der Plattform erhalten möchtest. Wenn du E-Mails aktivierst, musst du der Weitergabe deiner E-Mail-Adresse an den E-Mail-Dienst zustimmen.',
            typesTitle: 'Benachrichtigungstypen',
            typesText: 'Es gibt acht verschiedene Typen. Für jeden kannst du einzeln wählen, ob du per App, E-Mail und/oder Feed informiert werden willst:',
            typeNews: 'Neuigkeiten - Wenn neue Neuigkeiten gepostet werden.',
            typeComments: 'Kommentare - Wenn jemand auf einen deiner Kommentare antwortet.',
            typeEvents: 'Neue Termine - Wenn neue Termine erstellt werden.',
            typeEventChanges: 'Terminänderungen - Wenn sich der Status deiner Anmeldung ändert.',
            typeExchanges: 'Tausch-Anfragen - Wenn sich der Status deiner Tausch-Anfrage ändert.',
            typeGroups: 'Gruppenzuweisung - Wenn du einer Gruppe hinzugefügt wirst.',
            typeProfile: 'Profiländerungen - Wenn ein Mitglied ein überwachtes Feld ändert.',
            typeProcurement: 'Beschaffung - Wenn eine Beschaffungsanfrage für dich erstellt wird.',
            tip: 'Auch ohne E-Mail-Benachrichtigungen siehst du alle Infos auf der Übersicht. E-Mails sind nur ein extra Hinweis.',
        },
        theming: {
            title: 'Erscheinungsbild',
            subtitle: 'Farbschema, Modus und Stil anpassen.',
            whatIs: 'Was kann ich hier einstellen?',
            whatIsText: 'Wähle ein Farbschema, den Modus (Hell/Dunkel) und den Stil (Abgerundet/Eckig). Wenn die Wache das erlaubt, kannst du dein eigenes Erscheinungsbild wählen.',
            tip: 'Deine Auswahl wird sofort gespeichert und auf allen Geräten übernommen.',
        },
        sessions: {
            title: 'Sitzungen & Konto',
            subtitle: 'Aktive Sitzungen verwalten und Kontodaten exportieren.',
            whatIs: 'Was sind Sitzungen?',
            whatIsText: 'Jedes Gerät, auf dem du angemeldet bist, hat eine eigene Sitzung. Hier siehst du alle aktiven Sitzungen und kannst einzelne oder alle abmelden.',
            listTitle: 'Aktive Sitzungen',
            listText: 'Jede Sitzung zeigt das Betriebssystem, den Browser, wann die Sitzung zuletzt benutzt wurde und den Standort. Die aktuelle Sitzung ist farbig markiert. Andere Sitzungen kannst du einzeln abmelden oder alle auf einmal. Eine Glocke zeigt, auf welchen Geräten Push-Benachrichtigungen ankommen. Mit „Push entfernen“ bekommt das Gerät keine mehr, ohne dass die Sitzung abgemeldet wird.',
            gdprTitle: 'Datenexport',
            gdprText: 'Du kannst jederzeit alle deine Daten als ZIP-Datei exportieren (DSGVO-Auskunft). Die Datei enthält alle gespeicherten Informationen über dich.',
            deleteTitle: 'Konto löschen',
            deleteText: 'Wenn du dein Konto löschen möchtest, findest du hier den Button dafür. Achtung: Das Löschen ist endgültig und kann nicht rückgängig gemacht werden.',
            tip: 'Wenn du ein fremdes Gerät benutzt hast, melde die Sitzung hier ab.',
        },
        security: {
            title: 'Sicherheit',
            subtitle: 'Passwort ändern und Zwei-Faktor-Authentifizierung verwalten.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Hier kannst du dein Passwort ändern, Passkeys verwalten und die Zwei-Faktor-Authentifizierung (2FA) einrichten. 2FA schützt dein Konto zusätzlich, falls dein Passwort einmal in falsche Hände gerät.',
            passkeysTitle: 'Passkeys (Anmeldung ohne Passwort)',
            passkeysText: 'Ein Passkey ist eine Anmeldung ohne Passwort: Dein Gerät fragt dich nach Fingerabdruck, Gesicht oder deiner Geräte-PIN, und das war es. Der Fingerabdruck bleibt dabei auf deinem Gerät und erreicht uns nie. Unter „Anmeldung" legst du Passkeys an, benennst sie um und löschst sie wieder; direkt nach dem Anlegen probierst du ihn einmal aus, damit du weißt, dass er funktioniert.',
            passkeysPasswordText: 'Dein Passwort funktioniert weiter, solange du es nicht selbst abschaltest. Ehrlich gesagt heißt das: Dein Konto hat dann zwei Wege hinein, nicht weniger Angriffsfläche. Erst der Schalter „Anmeldung mit Passwort" schließt den Passwort-Weg, und „Passwort vergessen" öffnet ihn jederzeit wieder.',
            passkeysLostText: 'Handy verloren? Melde dich mit deinem Passwort an und lösche den alten Passkey, oder nutze den Link zum Zurücksetzen des Passworts. Auf einem fremden oder neuen Gerät hilft dir außerdem „Mit einem anderen Gerät anmelden" auf der Anmeldeseite: Du gibst deine E-Mail-Adresse ein, scannst den QR-Code mit deinem Handy und wählst dort die Zahl, die vor dir steht.',
            twoFactorTitle: 'Zwei-Faktor-Authentifizierung (Authenticator-App)',
            twoFactorText: 'Richte eine Authenticator-App (z. B. Google Authenticator, Authy, 1Password, Bitwarden) ein. Beim Login gibst du zusätzlich zum Passwort einen sechsstelligen Code aus der App ein.',
            totpSetup: 'Klick im Bereich „Authenticator-App" auf „Einrichten". Scanne den QR-Code mit deiner App und gib einmalig den angezeigten 6-stelligen Code ein, um die Einrichtung zu bestätigen.',
            webauthnTitle: 'Sicherheitsschlüssel (FIDO2 / WebAuthn)',
            webauthnText: 'Zusätzlich oder anstelle der App kannst du einen Hardware-Sicherheitsschlüssel (z. B. Yubikey) oder eine Plattform-Authentifizierung (Touch ID, Windows Hello) registrieren. Vergib einen wiedererkennbaren Namen je Schlüssel und registriere bei Bedarf mehrere - z. B. einen aktiven und einen Backup-Schlüssel.',
            backupTitle: 'Wiederherstellungscodes',
            backupText: 'Beim ersten Einrichten erhältst du 10 einmalig nutzbare Wiederherstellungscodes. Bewahre sie an einem sicheren Ort auf (Passwort-Manager, Ausdruck im Safe). Mit ihnen kommst du zurück in dein Konto, falls du Gerät und Schlüssel verlierst. Du kannst sie jederzeit neu erzeugen - alte Codes werden dann sofort ungültig.',
            trustedDevicesTitle: 'Vertraute Geräte',
            trustedDevicesText: 'Beim Login kannst du dieses Gerät optional als „vertraut" markieren. Solange das Vertrauen gültig ist (bis zu 30 Tage, einstellbar), wirst du auf diesem Gerät nicht erneut nach dem 2FA-Code gefragt. Den Vertrauensstatus kannst du in den Sicherheitseinstellungen pro Gerät widerrufen.',
            anotherDeviceTitle: 'Ein Gerät über ein anderes freischalten',
            anotherDeviceText: 'Auf dem neuen Gerät gibst du zuerst deine E-Mail-Adresse oder deinen Benutzernamen ein. Danach zeigt es einen QR-Code und eine zweistellige Zahl. Den QR-Code scannst du mit einem Gerät, auf dem du schon angemeldet bist; dort siehst du, welches Gerät fragt, von wo und wann.',
            anotherDeviceNumberText: 'Zum Schluss wirst du nach der Zahl gefragt und wählst sie aus sechs aus. Wähle nur die Zahl, die du auf dem neuen Gerät wirklich vor dir siehst. Bekommst du einen QR-Code geschickt, kann dir niemand die Zahl zeigen, und genau daran erkennst du, dass etwas nicht stimmt.',
            anotherDeviceWrongNumberText: 'Eine falsch gewählte Zahl beendet die Anfrage. Das ist Absicht: So bleibt es bei einem einzigen Versuch, und das neue Gerät muss eine neue Anfrage stellen. Ohne Scanner gibst du statt des QR-Codes den Code ein, der auf dem neuen Gerät steht.',
            anotherDeviceSignIn: 'Du hast dabei zwei Möglichkeiten. Entweder legt das neue Gerät einen Passkey an, dann meldest du dich dort künftig ohne zweites Gerät an. Oder es wird nur angemeldet, ohne dass etwas gespeichert wird. Das zweite ist für geliehene oder fremde Geräte gedacht: es bleibt nichts zurück, und die Anmeldung endet mit der Sitzung.',
            anotherDeviceGuardian: 'Betreust du Mitglieder, kannst du beim Freischalten auswählen, wen du anmeldest. So kommt ein Kind ohne eigenes Passwort an einem Gerät in der Wache hinein.',
            stepUpTitle: 'Sicherheitsbestätigung bei sensiblen Aktionen',
            stepUpText: 'Aktionen wie Passwortänderung, Kontoabmeldungen, das Entfernen von 2FA oder das Ändern von Rollen erfordern eine frische Bestätigung mit deinem zweiten Faktor. So bleibt eine gestohlene Sitzung allein nicht ausreichend, um sensible Vorgänge zu starten.',
            stepUpAnotherDevice: 'Hast du auf dem Gerät vor dir weder Passwort noch Passkey, kannst du stattdessen auf einem Gerät bestätigen, auf dem du schon angemeldet bist. Dort steht, was bestätigt wird, und du antwortest dort mit deinem Passkey oder Passwort. Ein Gerät, das selbst nur so angemeldet wurde, kann diese Bestätigung nicht geben.',
            lockedOutTitle: 'Was tun, wenn ich ausgesperrt bin?',
            lockedOutText: 'Gerät verloren? Nutze einen Wiederherstellungscode beim Login. Hast du auch die nicht mehr, kontaktiere eine Wachen-Administration oder die Instanz-Administration - sie kann deine 2FA-Einrichtung zurücksetzen. Du wirst beim nächsten Login zur Neueinrichtung aufgefordert.',
            tip: 'Wenn du nur ein Gerät als zweiten Faktor nutzt, drucke die Wiederherstellungscodes aus oder lege sie in einem Passwort-Manager ab. Idealerweise registrierst du zusätzlich einen zweiten Hardware-Schlüssel als Backup.',
        },
        notifications: {
            title: 'Benachrichtigungen',
            subtitle: 'E-Mail- und App-Benachrichtigungen konfigurieren.',
            whatIs: 'Wie funktionieren Benachrichtigungen?',
            whatIsText: 'Du kannst für jeden Benachrichtigungstyp einzeln festlegen, ob du per App und/oder per E-Mail informiert werden willst. E-Mail-Benachrichtigungen erfordern eine aktive E-Mail-Konfiguration.',
            typesTitle: 'Benachrichtigungstypen',
            typesText: 'Die Typen sind Neuigkeiten, Kommentare, Erwähnungen, neue Termine, Kommentare zu Terminen, Anmeldungen, Gruppen, Profil, Beschaffung und Ablaufdaten. „Kommentare zu Terminen" betrifft nur, wer Termine verwaltet: Jeder neue Kommentar, der unter einem Termin eine Unterhaltung beginnt, landet bei dir, auch von Mitgliedern einer Partnerwache. Bist du im Kommentar erwähnt, bekommst du nur die Erwähnung.',
            matrixTitle: 'Benachrichtigungsmatrix',
            matrixText: 'Für jeden Typ kannst du drei Kanäle einzeln aktivieren: App (erscheint auf der Übersicht), E-Mail und Feed. Die Tabelle zeigt jeden Typ mit Schaltern für jeden Kanal. Typen eines Moduls, das deine Wache ausgeschaltet hat, stehen nicht in der Tabelle; deine Einstellung dazu bleibt erhalten.',
            matrixNoMail: 'Hat deine Wache keinen E-Mail-Versand eingerichtet und teilt die Instanz ihren auch nicht mit ihr, fehlen der Schalter für E-Mails und die Spalte „E-Mail“. Ein Hinweis oben zeigt dann, dass Benachrichtigungen nicht per E-Mail kommen können.',
            pushTitle: 'Push-Benachrichtigungen',
            pushText: 'Mit Push-Benachrichtigungen erscheinen Benachrichtigungen auf deinem Handy oder Computer, auch wenn Ember geschlossen ist. Du schaltest sie oben auf dieser Seite für das Gerät ein, auf dem du gerade bist; der Browser fragt dann einmal nach der Erlaubnis. Die Spalte „Push“ legt fest, welche Arten gepusht werden. Auf iPhone und iPad geht das nur, wenn Ember auf dem Home-Bildschirm liegt. Neue Nachrichten aus deinen Unterhaltungen kommen ebenfalls als Push, außer aus stummgeschalteten und solange du Ember offen hast; das schaltest du auf der Karte mit „Nachrichten per Push“ für dein ganzes Konto.',
            pushRemove: 'Abschalten kannst du sie hier mit „Entfernen“, in der Liste deiner Anmeldungen mit „Push entfernen“ oder in den Einstellungen des Browsers. Wer sich abmeldet, bekommt auf dem Gerät ebenfalls keine Pushes mehr. Der volle Text erscheint auch auf dem Sperrbildschirm, wenn du das in den Einstellungen deines Telefons nicht ausblendest.',
            feedsTitle: 'Feed-Token',
            feedsText: 'Du kannst einen persönlichen Feed-Token generieren, um deine Benachrichtigungen als iCal-, RSS- oder Atom-Feed zu abonnieren. Kopiere die jeweilige URL in deine Kalender- oder Feed-App.',
            guidesTitle: 'Anleitungen',
            guidesText: 'Detaillierte Anleitungen zum Einrichten der Feeds findest du hier:',
            rssFeedGuide: 'RSS/Atom-Anleitung',
            icalGuide: 'iCal-Anleitung',
            tip: 'App-Benachrichtigungen erscheinen auf der Übersicht. E-Mails und Feeds sind zusätzliche Kanäle.',
        },
        feedPhone: {
            title: 'Den Feed aufs Handy holen',
            subtitle: 'Ein Weg, auf dem dich eine Benachrichtigung außerhalb von Ember erreicht, auch ohne Push-Benachrichtigungen. '
                + 'Ein Weg, einmal zu Ende erzählt: Feeder unter Android, NetNewsWire auf dem iPhone.',
            whyTitle: 'Warum überhaupt eine App',
            whyText: 'Der Feed ist eine Adresse, die deine Benachrichtigungen ausliefert. Eine Reader-App '
                + 'holt sie regelmäßig ab und zeigt dir, was neu ist, ohne dass du dich in Ember einloggen '
                + 'musst. Das ist der entscheidende Unterschied: eine Benachrichtigung in der App siehst du '
                + 'erst, wenn du Ember von dir aus aufmachst. Neben den Push-Benachrichtigungen ist der Feed '
                + 'ein Weg, auf dem sie dich erreicht, ohne dass du daran denken musst.',
            urlTitle: 'Zuerst die Adresse holen',
            urlText: 'Geh in Ember auf Einstellungen und dann Benachrichtigungen und erstelle dir dort einen '
                + 'Feed-Token, falls du noch keinen hast. Kopiere die Atom-Adresse. Schick sie dir selbst, '
                + 'etwa per Mail oder Messenger, dann kannst du sie auf dem Handy einfügen statt abzutippen. '
                + 'Behandle sie wie ein Passwort: wer sie hat, liest deine Benachrichtigungen mit.',
            androidTitle: 'Android mit Feeder',
            androidIntro: 'Feeder ist kostenlos, werbefrei und quelloffen. Es gibt sie im Play Store und in '
                + 'F-Droid.',
            android1: 'Installiere „Feeder" aus dem Play Store oder aus F-Droid.',
            android2: 'Öffne die App. Beim ersten Start ist die Liste leer, das ist richtig so.',
            android3: 'Tippe unten rechts auf das Plus.',
            android4: 'Füge die kopierte Atom-Adresse in das Feld ein und tippe auf „Suchen".',
            android5: 'Feeder zeigt dir den gefundenen Feed. Bestätige mit „OK", dann steht er in deiner Liste.',
            androidAfter: 'Stell in den Einstellungen von Feeder ein, wie oft abgeholt wird, und lass die '
                + 'Benachrichtigungen der App an. Ohne sie holt Feeder zwar ab, zeigt dir aber nichts an, und '
                + 'dann hast du denselben Zustand wie vorher: du erfährst es, wenn du nachschaust.',
            iosTitle: 'iPhone und iPad mit NetNewsWire',
            iosIntro: 'NetNewsWire ist kostenlos und quelloffen und liegt im App Store.',
            ios1: 'Installiere „NetNewsWire" aus dem App Store.',
            ios2: 'Öffne die App und tippe oben links auf das Plus.',
            ios3: 'Wähle „Add Web Feed".',
            ios4: 'Füge die kopierte Atom-Adresse ein.',
            ios5: 'Tippe auf „Add". Der Feed steht danach unter „On My iPhone".',
            iosAfter: 'Erlaube NetNewsWire Mitteilungen, wenn iOS danach fragt, sonst holt die App zwar ab, '
                + 'zeigt dir aber nichts davon an. Über iCloud kann sie deine Feeds außerdem zwischen iPhone, '
                + 'iPad und Mac abgleichen.',
            quietTitle: 'Was in den Feed gehört',
            quietText: 'Was im Feed steht, entscheidest du in Ember unter Benachrichtigungen, je Zeile '
                + 'einzeln. Setz dort alles in den Feed, wovon du wirklich erfahren willst. Nur in der App '
                + 'bedeutet: du erfährst davon, wenn du das nächste Mal von dir aus hineinschaust, und bis '
                + 'dahin kann die Absage längst zu spät sein. Der Feed ist der einzige Weg, auf dem dich eine '
                + 'Benachrichtigung außerhalb von Ember erreicht.',
            troubleTitle: 'Wenn nichts ankommt',
            troubleText: 'Kommt nichts an, sind es fast immer drei Dinge. Die Adresse ist beim Kopieren '
                + 'abgeschnitten worden, dann hol sie dir noch einmal. Es steht schlicht nichts Neues an, '
                + 'denn ein leerer Feed sieht genauso aus wie ein falsch eingerichteter. Oder der Token wurde '
                + 'neu erzeugt, dann gilt die alte Adresse nicht mehr und du trägst die neue ein.',
            tip: 'Erzeugst du den Token neu, werden alle alten Adressen ungültig. Das ist der Weg, wenn ein '
                + 'Gerät abhandenkommt.',
        },
        rssFeed: {
            title: 'RSS/Atom-Feed einrichten',
            subtitle: 'Benachrichtigungen in deinem Lieblings-Reader abonnieren.',
            whatIs: 'Was sind RSS/Atom-Feeds?',
            whatIsText: 'RSS und Atom sind Standard-Formate, mit denen du Neuigkeiten und Benachrichtigungen in externen Apps abonnieren kannst - ohne dich jedes Mal einzuloggen. Dein Feed-Token sorgt dafür, dass nur du deine Benachrichtigungen siehst.',
            tokenTitle: 'Feed-Token erstellen',
            tokenText: 'Gehe zu Einstellungen → Benachrichtigungen und klicke auf „Feed-Token erstellen". Kopiere die angezeigte RSS- oder Atom-URL.',
            stepsTitle: 'Allgemeine Schritte',
            step1: 'Erstelle einen Feed-Token in den Benachrichtigungseinstellungen.',
            step2: 'Kopiere die RSS- oder Atom-URL.',
            step3: 'Füge die URL in deinem RSS-Reader oder E-Mail-Programm ein.',
            thunderbirdTitle: 'Thunderbird',
            thunderbirdText: 'In Thunderbird: Datei → Neues Konto → Feed-Konto. Dann Rechtsklick auf das Feed-Konto → Feed-Abonnement → URL einfügen. Thunderbird unterstützt RSS und Atom nativ - Benachrichtigungen erscheinen wie E-Mails.',
            outlookTitle: 'Outlook (Desktop & Web)',
            outlookText: 'Outlook unterstützt RSS-Feeds direkt. Gehe zu Datei → Kontoeinstellungen → RSS-Feeds → Neu. Füge die RSS-URL ein. In Outlook im Web findest du die Option unter Einstellungen → Feeds. Neue Benachrichtigungen erscheinen in deinem RSS-Ordner.',
            androidTitle: 'Android',
            androidText: 'Installiere einen RSS-Reader wie „Feeder" (F-Droid/Play Store), „Read You" oder „Newsblur". Öffne die App, tippe auf Feed hinzufügen und füge die RSS- oder Atom-URL ein. Die meisten Reader unterstützen beide Formate.',
            iosTitle: 'iPhone / iPad',
            iosText: 'Installiere einen RSS-Reader wie „NetNewsWire" (kostenlos), „Reeder" oder „Unread". Öffne die App, tippe auf Feed hinzufügen und füge die URL ein. NetNewsWire unterstützt auch iCloud-Sync zwischen Geräten.',
            webTitle: 'Web-basierte Reader',
            webText: 'Dienste wie Feedly, Inoreader oder The Old Reader funktionieren im Browser und auf allen Geräten. Melde dich bei einem Dienst an, klicke auf „Feed hinzufügen" und füge deine Feed-URL ein.',
            phoneTitle: 'Schritt für Schritt auf dem Handy',
            phoneText: 'Die Absätze oben nennen mehrere Apps zur Auswahl. Wenn du lieber einen Weg zu Ende '
                + 'erzählt bekommst, mit Feeder unter Android und NetNewsWire auf dem iPhone:',
            phoneLink: 'Den Feed aufs Handy holen',
            richEntriesTitle: 'Was steht in einem Feed-Eintrag?',
            richEntriesText: 'Jeder Eintrag hat einen sprechenden Titel (z. B. „Neuigkeit: Übungsplan Q3" oder „Anmeldung ✓ Bestätigt: Offenes Training"), eine semantische Definitionsliste mit allen relevanten Details, eine eingebettete Vorschau bei Fundsachen und einen großen „Im Browser öffnen"-Button. Termin-Benachrichtigungen zeigen Beginn, Ende, Treffpunkt und alle gesetzten Feld-Werte. Lager-, Tausch- und Beschaffungs-Hinweise tragen Inventartyp; Tickets zeigen Titel, Zuständig und Priorität; Prozeduren zeigen den Fortschritt (z. B. „5 von 12 Punkten"). Wiederkehrende Termine zeigen das konkrete Datum der jeweiligen Wiederholung.',
            tip: 'Wenn du den Feed-Token neu generierst, werden alle alten URLs ungültig. Du musst sie dann in deinen Apps aktualisieren.',
        },
        icalFeed: {
            title: 'iCal-Kalender einrichten',
            subtitle: 'Deine Termine in einer externen Kalender-App anzeigen.',
            whatIs: 'Was ist ein iCal-Abo?',
            whatIsText: 'iCal ist ein Standard-Format für Kalender. Wenn du die iCal-URL abonnierst, erscheinen deine Wach-Termine automatisch in deiner Kalender-App - und werden regelmäßig aktualisiert.',
            tokenTitle: 'Feed-Token erstellen',
            tokenText: 'Gehe zu Einstellungen → Benachrichtigungen und erstelle einen Feed-Token. Kopiere die iCal-URL. Termine, die du abgelehnt hast, werden automatisch ausgeblendet. Bei Terminen mit Anmeldung gilt das nach dem Anmeldeschluss auch für eine offene Antwort: nur ein zugesagter Platz bleibt im Kalender stehen. Solange die Anmeldung läuft, bleibt der Termin sichtbar.',
            stepsTitle: 'Allgemeine Schritte',
            step1: 'Erstelle einen Feed-Token in den Benachrichtigungseinstellungen.',
            step2: 'Kopiere die iCal-URL (endet auf .ics).',
            step3: 'Füge die URL als Kalender-Abo in deiner Kalender-App ein.',
            googleTitle: 'Google Kalender',
            googleText: 'Öffne calendar.google.com → „Weitere Kalender" (+ Zeichen links) → „Per URL". Füge die iCal-URL ein und klicke auf „Kalender hinzufügen". Der Kalender erscheint in der Seitenleiste und wird alle paar Stunden aktualisiert.',
            appleTitle: 'Apple Kalender (macOS)',
            appleText: 'Öffne die Kalender-App → Ablage → Neues Kalenderabonnement. Füge die iCal-URL ein. Wähle die Aktualisierungsfrequenz (z.B. stündlich). Der Kalender erscheint in der Seitenleiste unter „Abonniert".',
            iosTitle: 'iPhone / iPad',
            iosText: 'Gehe zu Einstellungen → Kalender → Accounts → Account hinzufügen → Andere → Kalenderabo hinzufügen. Füge die iCal-URL ein. Der Kalender synchronisiert sich automatisch und erscheint in der Kalender-App.',
            androidTitle: 'Android',
            androidText: 'Google Kalender auf Android synchronisiert abonnierte Kalender automatisch (siehe Google Kalender oben). Alternativ: Installiere „ICSx5" (F-Droid/Play Store), füge die URL hinzu - die Termine erscheinen dann in jeder Kalender-App auf dem Gerät.',
            outlookTitle: 'Outlook',
            outlookText: 'In Outlook Desktop: Kalender-Ansicht → Kalender hinzufügen → Aus dem Internet. Füge die iCal-URL ein. In Outlook im Web: Kalender → Kalender hinzufügen → Aus dem Internet abonnieren.',
            thunderbirdTitle: 'Thunderbird',
            thunderbirdText: 'In Thunderbird: Kalender-Ansicht → Neuer Kalender → Im Netzwerk → Format: iCalendar (ICS). Füge die URL ein und gib dem Kalender einen Namen. Thunderbird aktualisiert den Kalender regelmäßig.',
            tip: 'Kalender-Apps aktualisieren Abos in der Regel alle paar Stunden. Kurzfristige Änderungen siehst du möglicherweise erst nach der nächsten Synchronisation.',
            categoriesTitle: 'Kategorien weglassen',
            categoriesText: 'Unter dem iCal-Abo wählst du Kategorien, die dein Kalender weglassen soll, zum Beispiel alles außer Übungen. Ohne Auswahl erscheinen alle Kategorien, Termine ohne Kategorie erscheinen immer. Termine, zu denen du oder jemand in deiner Obhut angemeldet ist, bleiben im Kalender, auch wenn ihre Kategorie weggelassen wird. Die Adresse bleibt dabei gleich.',
            sharedTitle: 'Ein Kalender für die ganze Wache',
            sharedText: 'Dein Abo zeigt deine eigenen Anmeldungen und gehört dir. Für einen gemeinsamen Kalender, etwa einen Bildschirm in der Wache, legt die Terminverwaltung einen Kalender-Feed der Wache an.',
        },
        modules: {
            title: 'Module',
            subtitle: 'Funktionsmodule der Wache aktivieren und deaktivieren.',
            whatIs: 'Was sind Module?',
            whatIsText: 'Module sind Funktionsbereiche wie Inventar, Termine, Neuigkeiten oder Quiz. Deaktivierte Module sind für alle Mitglieder unsichtbar. Das ist nützlich, wenn du bestimmte Funktionen nicht benötigst.',
            howToTitle: 'Module ein- und ausschalten',
            howToText: 'Jedes Modul hat einen Schalter, und unter seinem Namen steht, wofür es da ist. Ist der Schalter aktiv (grün), ist das Modul für alle Mitglieder sichtbar. Ist der Schalter aus (rot), wird das Modul ausgeblendet. Keine Daten gehen verloren.',
            partsTitle: 'Teile des Inventars',
            partsText: 'Vorgänge, Verleih, Beschaffung, das Selbstprüfen der Ausrüstung und Inventarprüfungen haben eigene Schalter unter dem Inventar. So kann eine Wache zum Beispiel ihr Inventar führen, ohne Ausrüstung an Partnerwachen zu verleihen. Ist das Inventar selbst aus, sind auch alle seine Teile aus.',
            effectsTitle: 'Was ein ausgeschaltetes Modul mitnimmt',
            effectsText: 'Ein ausgeschaltetes Modul verschwindet ganz: Seine Seiten sind nicht mehr erreichbar, seine Benachrichtigungen werden weder angezeigt noch gezählt noch gemailt, und seine Berechtigungen stehen nicht mehr zur Auswahl und gelten nicht. Partnerwachen und öffentliche Seiten sehen nichts mehr davon. Vergebene Berechtigungen und vorhandene Benachrichtigungen bleiben gespeichert und sind wieder da, sobald das Modul eingeschaltet wird.',
            clusterText: 'Schaltet der Verband ein Modul oder einen Teil davon ab, ist der Schalter gesperrt und nennt den Verband.',
            financeTitle: 'Finanzen',
            financeText: 'Bei einer neuen Organisation sind die Finanzen ausgeschaltet. Schaltest du sie zum ersten Mal ein, darf das Team danach Erstattungen beantragen. Diese Berechtigung kannst du unter Mitglieder → Typberechtigungen wieder wegnehmen; beim nächsten Einschalten kommt sie nicht zurück. Wer die Finanzen einrichtet, sieht neben den eingeschalteten Finanzen „Einrichten“ und kommt damit zur Einrichtung.',
            tip: 'Module können jederzeit wieder aktiviert werden - die Daten bleiben erhalten.',
        },
        import: {
            title: 'Import / Export',
            subtitle: 'Wach-Daten importieren, exportieren und transferieren.',
            whatIs: 'Was kann ich hier tun?',
            whatIsText: 'Du kannst Wach-Daten als Datei exportieren und auf einer anderen Instanz wieder importieren. Außerdem kannst du einen Transfer-Code erstellen, um die gesamte Wache auf eine andere Ember-Instanz zu übertragen.',
            importTitle: 'Daten importieren',
            importText: 'Gib die URL der Quell-Instanz und den Transfer-Token ein, um die Daten einer anderen Wache zu importieren. Der Import überschreibt bestehende Daten.',
            transferTitle: 'Wach-Transfer',
            transferText: 'Ein Transfer-Code ermöglicht es, die Wache mit allen Daten auf eine andere Ember-Instanz zu verschieben. Der Code ist 24 Stunden gültig.',
            tip: 'Der Transfer-Code ist 24 Stunden gültig. Stelle sicher, dass die Ziel-Instanz bereit ist, bevor du ihn erstellst.',
        },
        mailConfig: {
            title: 'E-Mail-Konfiguration',
            subtitle: 'So richtest du den E-Mail-Versand für deine Wache ein.',
            whatIs: 'Was ist die E-Mail-Konfiguration?',
            whatIsText: 'Hier legst du fest, wie deine Wache E-Mails an Mitglieder verschickt - zum Beispiel Benachrichtigungen über neue Termine, Neuigkeiten oder Einladungen zu Umfragen.',
            whatIsText2: 'Du brauchst einen E-Mail-Anbieter, damit E-Mails versendet werden können. Ohne Konfiguration werden keine Benachrichtigungen per E-Mail verschickt.',
            fallbackTitle: 'Ausweichanbieter',
            fallbackText: 'Unter der Konfiguration kannst du weitere Anbieter in einer Reihenfolge '
                + 'hinterlegen. Scheitert der Versand über den ersten, übernimmt der nächste. Jeder '
                + 'bekommt eine eigene Anzahl Versuche, bevor weitergerückt wird.',
            fallbackText2: 'Das hilft vor allem, wenn nicht deine Nachricht, sondern der '
                + 'Absendeserver deines Anbieters abgelehnt wird - etwa weil er auf einer Sperrliste '
                + 'gelandet ist. In dem Fall wird sofort der nächste Anbieter genommen, weil ein '
                + 'weiterer Versuch über denselben Weg genauso abgelehnt würde. Deine Wache bleibt '
                + 'dabei bei ihren eigenen Anbietern; es wird nie still über den Versand der Instanz '
                + 'ausgewichen.',
            providersTitle: 'Welche Anbieter gibt es?',
            providersText: 'Du kannst aus mehreren Anbietern wählen oder einen eigenen SMTP-Server einrichten:',
            providerNone: 'Nicht konfiguriert - Es werden keine E-Mails versendet.',
            providerSmtp: 'Eigener SMTP-Server - Du gibst die Zugangsdaten deines eigenen Mailservers ein.',
            providerRapidmail: 'RapidMail - Ein deutscher E-Mail-Dienst mit SMTP-Relay.',
            providerBrevo: 'Brevo - Ein internationaler Anbieter mit kostenlosem Einsteigertarif.',
            providerSweego: 'Sweego - Ein französischer Anbieter mit kostenlosem Starttarif.',
            providerTwilio: 'Twilio (SendGrid) - Ein US-Anbieter mit großem Freikontingent.',
            providerKeysNote:
                'Wichtig: Diese Anbieter brauchen ihre SMTP-Zugangsdaten, nicht den normalen API-Schlüssel. Eine Schritt-für-Schritt-Anleitung für jeden Anbieter findest du hier:',
            euTitle: 'Welche Anbieter hosten in der EU?',
            euText: 'Wenn dir Datenschutz wichtig ist, achte darauf, wo deine E-Mails verarbeitet werden:',
            euRapidmail: 'RapidMail - Hostet komplett in Deutschland. Ideal für maximalen Datenschutz.',
            euBrevo: 'Brevo - Hostet in der EU (Frankreich/Deutschland). DSGVO-konform.',
            euSweego: 'Sweego - Hostet in Frankreich (EU). DSGVO-konform.',
            euTwilio: 'Twilio (SendGrid) - Hostet hauptsächlich in den USA. Daten werden außerhalb der EU verarbeitet.',
            freeTitle: 'Kostenlose Tarife und Einschränkungen',
            freeText: 'Viele Anbieter haben einen kostenlosen Tarif, aber mit Einschränkungen:',
            freeBrevo: 'Brevo - 300 E-Mails pro Tag kostenlos. Kein monatliches Limit.',
            freeSweego: 'Sweego - 500 E-Mails pro Tag kostenlos im Starttarif. Ideal für kleinere Wachen.',
            freeTwilio: 'Twilio (SendGrid) - 100 E-Mails pro Tag kostenlos. Für größere Wachen schnell zu wenig.',
            freeRapidmail: 'RapidMail - Kein kostenloser Tarif. Bezahltes Abonnement erforderlich.',
            senderTitle: 'Absender-Einstellungen',
            senderText: 'Für jeden Anbieter musst du eine Absender-Adresse und einen Absender-Namen festlegen:',
            senderAddress: "Absender-Adresse - Die E-Mail-Adresse, von der die Nachrichten kommen (z.B. noreply{'@'}jugendfeuerwehr.de).",
            senderName: 'Absender-Name - Der Name, der im Posteingang angezeigt wird (z.B. „Jugendfeuerwehr Musterstadt").',
            smtpTitle: 'Eigener SMTP-Server',
            smtpText: 'Wenn du einen eigenen SMTP-Server nutzt, musst du folgende Daten eingeben:',
            smtpHost: 'SMTP-Host - Die Adresse deines Mailservers (z.B. mail.example.com).',
            smtpPort: 'SMTP-Port - Meistens 587 (mit STARTTLS) oder 465 (mit SSL). Unter der Verschlüsselung steht der übliche Port. Passt der eingetragene nicht dazu, weist Ember darauf hin, speichert ihn aber trotzdem, denn manche Anbieter nutzen bewusst einen anderen.',
            smtpUser: 'SMTP-Benutzer - Dein Benutzername beim Mailserver.',
            smtpPassword: 'SMTP-Passwort - Das Passwort für deinen Mailserver.',
            smtpEncryption: 'Verschlüsselung - Bei Port 587 meist STARTTLS, bei Port 465 SSL/TLS. Bei STARTTLS muss der Server die Verschlüsselung anbieten, sonst verschickt Ember nichts. „Unverschlüsselt" nur für einen Mailserver im eigenen, geschützten Netz wählen, der keine Verschlüsselung kann: Dann gehen Passwort und Mails lesbar über das Netz.',
            smtpProviderInfo: 'Bei einem eigenen SMTP-Server gibst du außerdem einen Anbieter-Namen und eine Datenschutz-URL an. Diese Informationen werden in E-Mails angezeigt.',
            limitsTitle: 'Sendelimits',
            limitsText: 'Du kannst ein tägliches und ein monatliches Sendelimit festlegen, um Kosten zu kontrollieren:',
            limitsDaily: 'Tägliches Limit - Maximale Anzahl an E-Mails pro Tag.',
            limitsMonthly: 'Monatliches Limit - Maximale Anzahl an E-Mails pro Monat.',
            limitsUsage: 'Unter den Limits siehst du, wie viele E-Mails heute und diesen Monat bereits gesendet wurden.',
            testTitle: 'Verbindung testen',
            testText: 'Mit dem Button „Verbindung testen" prüfst du, ob die Zugangsdaten stimmen. Mit „Test-Mail an mich senden" schickst du dir selbst eine echte Test-E-Mail an deine eigene Adresse, um den Versand von Anfang bis Ende zu prüfen.',
            instanceTitle: 'Mailanbieter der Instanz',
            instanceText: 'Die Verwaltung der Instanz kann deiner Wache ihre eigenen Mailanbieter freigeben. Dann verschickt die Instanz eure Mails mit, sobald eure eigenen Anbieter für den Tag nichts mehr übrig haben. Hat deine Wache gar keinen eigenen Anbieter, gehen die Mails gleich über die Instanz.',
            instanceText2: 'Im Kasten „Mailanbieter der Instanz" siehst du, ob die Freigabe besteht und wie viele Mails heute schon über die Instanz gingen, gegen die feste Höchstzahl der Wache, wo eine gesetzt ist. Ist sie oder der Anteil aller Wachen erreicht, warten weitere Mails bis zum nächsten Tag. In der Zustellung stehen die Anbieter der Instanz unter euren eigenen, mit dem Zeichen „Instanz".',
            replyToText: 'Mails über die Instanz kommen von ihrer Adresse, aber mit dem Namen deiner Wache. Trag deshalb ganz oben auf der Seite eine Antwortadresse ein, damit Antworten bei euch ankommen. Sie gilt für alle Mails deiner Wache, auch über eure eigenen Anbieter.',
            tip: 'Für kleine Wachen reicht oft der kostenlose Tarif von Brevo oder Sweego. Beide hosten in der EU und sind DSGVO-konform.',
        },
        mailVendor: {
            title: '{vendor} einrichten',
            subtitle: 'So richtest du den E-Mail-Versand über {vendor} ein.',
            stepsTitle: 'Schritt für Schritt',
            formTitle: 'Diese Felder füllst du aus',
            senderTip:
                'Die Absender-Adresse sollte zu einer Domain gehören, die du beim Anbieter bestätigt hast. Sonst landen die E-Mails oft im Spam-Ordner.',
            webhookTitle: 'Rückmeldungen zur Zustellung einrichten',
            webhookIntro: 'Der Anbieter bestätigt beim Versand nur, dass er die Mail übernommen hat. '
                + 'Ob sie ankommt, entscheidet sich danach zwischen ihm und dem Empfängerserver. '
                + 'Damit Ember davon erfährt, trägst du beim Anbieter die Rückmeldeadresse ein, die '
                + 'dir in den Mail-Einstellungen angezeigt wird. Erst dann siehst du, ob eine Mail '
                + 'zugestellt, abgewiesen oder blockiert wurde, und erst dann wechselt Ember bei '
                + 'einer Blockierung selbsttätig auf den nächsten Anbieter.',
            webhookUnsupported: 'Für diesen Anbieter hat Ember noch keine Rückmeldungen. Der Versand '
                + 'und der Wechsel auf den nächsten Anbieter bei einem fehlgeschlagenen Versand '
                + 'funktionieren; eine Mail, die der Anbieter annimmt und die erst danach abgewiesen '
                + 'wird, bleibt hier aber unsichtbar.',
            BREVO: {
                webhookStep1: 'Öffne in Brevo „Einstellungen → Transaktionsbezogene E-Mails → '
                    + 'Webhook“ oder direkt app.brevo.com/webhooks/outbound/create.',
                webhookStep2: 'Klicke auf „Add a new webhook“ und füge die Adresse aus den '
                    + 'Mail-Einstellungen ein.',
                webhookStep3: 'Wähle mindestens die Ereignisse „delivered“, „softBounce“, '
                    + '„hardBounce“, „blocked“, „spam“ und „deferred“ aus und speichere.',
                webhookLink: 'https://help.brevo.com/hc/de/articles/360007666479',
                step1: 'Melde dich auf brevo.com an.',
                step2: 'Klicke rechts oben auf deinen Kontonamen und wähle „SMTP & API“.',
                step3: 'Wechsle auf den Reiter „SMTP“ und klicke auf „Neuen SMTP-Schlüssel erstellen“.',
                step4: 'Kopiere den Schlüssel (beginnt mit „xsmtpsib-“). Er wird nur einmal angezeigt.',
                step5: 'Trage hier deine Brevo-Anmelde-E-Mail und den kopierten SMTP-Schlüssel ein.',
            },
            RAPIDMAIL: {
                step1: 'Melde dich bei RapidMail an.',
                step2: 'Öffne Transaktionsmails → Projekte verwalten.',
                step3: 'Lege ein Projekt an oder öffne ein bestehendes über „Bearbeiten“.',
                step4: 'Dort werden dir Benutzername und Passwort für den Versand angezeigt.',
                step5: 'Trage beide Werte hier ein.',
            },
            SWEEGO: {
                webhookStep1: 'Öffne im Sweego-Dashboard „Webhooks“ und lege einen neuen an.',
                webhookStep2: 'Füge die Adresse aus den Mail-Einstellungen ein und wähle den Kanal '
                    + '„email“.',
                webhookStep3: 'Wähle mindestens „delivered“, „soft-bounce“, „hard_bounce“ und '
                    + '„complaint“ und speichere.',
                webhookStep4: 'Sweego signiert seine Meldungen mit einem eigenen Secret. Hinterlege '
                    + 'es in der Konfiguration, dann wird jede Meldung darauf geprüft und nicht nur '
                    + 'anhand der Adresse angenommen.',
                webhookLink: 'https://learn.sweego.io/docs/webhooks/setup',
                step1: 'Melde dich im Sweego-Dashboard an.',
                step2: 'Füge deine Domain hinzu und bestätige sie über die angezeigten DNS-Einträge.',
                step3: 'Erstelle danach SMTP-Zugangsdaten für die Domain.',
                step4: 'Kopiere Login und Passwort - sie werden nur einmal angezeigt.',
                step5: 'Trage beide Werte hier ein.',
            },
            TWILIO: {
                webhookStep1: 'Öffne in SendGrid „Settings → Mail Settings → Event Webhook“.',
                webhookStep2: 'Schalte den Event Webhook ein und füge die Adresse aus den '
                    + 'Mail-Einstellungen als „HTTP Post URL“ ein.',
                webhookStep3: 'Wähle die Ereignisse „Delivered“, „Bounced“, „Blocked“, „Deferred“ '
                    + 'und „Spam Reports“ aus und speichere.',
                webhookLink: 'https://www.twilio.com/docs/sendgrid/for-developers/tracking-events/event',
                step1: 'Melde dich bei SendGrid an.',
                step2: 'Öffne Settings → API Keys und klicke auf „Create API Key“.',
                step3: 'Wähle mindestens die Berechtigung zum E-Mail-Versand.',
                step4: 'Kopiere den Schlüssel (beginnt mit „SG.“). Er wird nur einmal angezeigt.',
                step5: 'Trage den Schlüssel hier ein - ein Benutzername ist nicht nötig.',
            },
        },
        attendanceConfig: {
            title: 'Anwesenheits-Konfiguration',
            subtitle: 'Vorlagen für die Anwesenheitserfassung einrichten.',
            whatIs: 'Was sind Anwesenheitsvorlagen?',
            whatIsText: 'Stell dir Vorlagen wie eine vorgefertigte Liste vor: Wenn du eine Anwesenheit startest, legt die Vorlage fest, welche Gruppen dabei sein sollen und welche Felder ausgefüllt werden müssen.',
            createTitle: 'Vorlage erstellen',
            createName: 'Gib der Vorlage einen Namen - zum Beispiel „Übungsabend" oder „Jugenddienst".',
            createGroups: 'Füge Gruppen hinzu - welche Mitgliedergruppen bei dieser Anwesenheit erwartet werden.',
            createFields: 'Füge Felder hinzu - zusätzliche Informationen, die pro Mitglied erfasst werden (z.B. „Bemerkung", „Dienstgrad").',
            fieldsTitle: 'Felder konfigurieren',
            fieldsText: 'Jedes Feld hat einen Typ:',
            fieldText: 'Text - Freier Text (z.B. Bemerkungen).',
            fieldNumber: 'Zahl - Nur Zahlen.',
            fieldBoolean: 'Ja/Nein - Ein Schalter für Ja oder Nein.',
            fieldEnum: 'Auswahl - Auswahl aus vorgegebenen Optionen. Die Optionen trägst du einzeln ein, eine pro Zeile; mit den Pfeilen änderst du ihre Reihenfolge.',
            fieldDate: 'Datum / Uhrzeit - Datum oder Uhrzeitangabe.',
            fieldsOptions: 'Du kannst festlegen, ob ein Feld ein Pflichtfeld ist, ob es einen Standardwert hat, und ob Mitglieder in diesem Feld automatisch als anwesend markiert werden.',
            tip: 'Du kannst bestehende Vorlagen duplizieren - so musst du nicht alles nochmal von vorne einrichten.',
        },
        membersConfig: {
            setsTitle: 'Feldgruppen',
            setsText: 'Eine Feldgruppe bündelt Felder, die zusammengehören, etwa Straße, Hausnummer, Postleitzahl '
                + 'und Ort zu einer Adresse. Welcher Gruppe ein Feld angehört, wählst du beim Bearbeiten des Felds. '
                + 'Vorlagen mit mehreren Feldern legen ihre Gruppe gleich mit an und stellen die Felder '
                + 'nebeneinander: bis zu drei in eine Zeile, bei der Adresse Straße und Hausnummer in eine und '
                + 'Postleitzahl und Ort in die nächste.',
            setsTogether: 'Die Felder einer Gruppe werden immer gemeinsam gestellt: Stellst du eines davon einer '
                + 'Zielgruppe, bekommt sie alle, und nimmst du eines weg, gehen alle. Im Formular stehen sie '
                + 'zusammen. Verschiebst du ein Feld innerhalb der Gruppe, bekommt die Gruppe diese Reihenfolge, '
                + 'auch in den Formularen der anderen Zielgruppen. Ziehst du ein Feld aus der Gruppe heraus, '
                + 'bleibt die Gruppe trotzdem zusammen: Sie steht dort, wo jetzt ihr vorderstes Feld steht, in der '
                + 'neuen Reihenfolge, auch in den anderen Formularen. Eine ganze Gruppe verschiebst du also am '
                + 'besten an ihrem ersten Feld. '
                + 'Pflicht, Breite und Änderbarkeit bleiben je Feld einstellbar. In der Feldliste und in der '
                + 'Formularvorschau stehen die Felder einer Gruppe eingerahmt unter ihrem Namen, und wählst du ein '
                + 'Feld einer Gruppe aus, gelten die Zielgruppen für die ganze Gruppe. Zum Auswählen für eine '
                + 'gemeinsame Zielgruppe hat in der Feldliste die Gruppe ein Kästchen in ihrer Kopfzeile, ihre '
                + 'einzelnen Felder haben keines: Ein Haken dort wählt alle Felder der Gruppe aus.',
            setsHeading: 'Mit „Name als Überschrift" steht der Name der Gruppe im Formular über ihren Feldern, '
                + 'ohne dass du eine eigene Überschrift anlegen musst. Löst du eine Gruppe auf, bleiben ihre '
                + 'Felder samt Antworten erhalten.',
            shownIfTitle: 'Felder, die erst nach einer Antwort erscheinen',
            shownIfText: 'Unter „Nur anzeigen, wenn" verbindest du ein Feld mit einer Ja/Nein-, Auswahl- oder '
                + 'Textfrage. Das Feld erscheint im Profil erst, wenn die Ja/Nein-Frage mit Ja beantwortet ist '
                + 'oder in der Auswahl oder dem Text etwas steht, und ist nur dann Pflicht. So fragt das Profil '
                + 'nach dem JuLeiCa-Ablaufdatum nur, wenn jemand eine JuLeiCa hat, und nach dem Ablauf des '
                + 'Führerscheins erst, wenn eine Klasse gewählt ist. '
                + 'Wird die Frage wieder auf Nein gesetzt oder geleert, bleibt die Antwort gespeichert und ist nur ausgeblendet.',
            shownIfScope: 'Das gilt nur, wenn jemand beide Felder gestellt bekommt. Wer nur das abhängige Feld '
                + 'bekommt, sieht es immer, mit seiner üblichen Pflicht-Einstellung.',
            shownIfRules: 'Ein Feld kann nur von einer Ja/Nein-, Auswahl- oder Textfrage desselben Profils '
                + 'abhängen, und eine Frage, von der andere abhängen, kann selbst nicht abhängen. Steht ein Feld '
                + 'in einer Feldgruppe, kann es nur von einer Frage derselben Gruppe abhängen. Löschst du eine '
                + 'solche Frage, von der '
                + 'andere Felder abhängen, nennt Ember diese Felder, und „Bedingungen entfernen und löschen" nimmt '
                + 'ihre Bedingung mit heraus. Bei einem anderen Typ geschieht das beim Speichern. Danach '
                + 'erscheinen sie immer, ihre Antworten bleiben erhalten. Die '
                + 'Vorlagen JuLeiCa, Leistungsspange und Führerschein legen die Verbindung gleich mit an.',
            title: 'Mitglieder-Konfiguration',
            subtitle: 'Profilfelder für Mitglieder einrichten.',
            whatIs: 'Was sind Profilfelder?',
            whatIsText: 'Profilfelder sind die Informationen, die im Profil jedes Mitglieds angezeigt werden - zum Beispiel Telefonnummer, Geburtstag, Kleidergröße oder Notfallkontakt.',
            whatIsText2: 'Du bestimmst hier, welche Felder es gibt und wie sie sich verhalten.',
            byRoleTitle: 'Eine Frage, viele Zielgruppen',
            byRoleText: 'Links stehen die Fragen, jede einmal beschrieben. Rechts steht, wem die '
                + 'gewählte Frage gestellt wird. Dieselbe Frage kann mehreren Zielgruppen gestellt '
                + 'werden, ohne zweimal zu existieren; so sammelt sie auch nur eine Antwort.',
            roleTrial: 'Probe - wer auf Probe dabei und noch kein Mitglied ist.',
            roleMember: 'Mitglieder - alle Mitglieder der Wache.',
            roleGuardian: 'Erziehungsberechtigte - wer andere Mitglieder verwaltet.',
            roleTeam: 'Team - Teammitglieder.',
            roleStationManager: 'Leitung - Leitungsmitglieder.',
            roleGroup: 'Gruppen - zusätzlich kann eine Frage einer Gruppe gestellt werden.',
            audiencesTitle: 'Was je Zielgruppe gilt',
            audiencesText: 'Breite, Pflicht und Änderbarkeit gehören zur Zielgruppe, nicht zur Frage. '
                + 'Solange nichts davon gesetzt ist, gilt, was bei der Frage selbst steht. So liest '
                + 'die Leitung ein Datum, das das Team schreibt, ohne dass es zwei Fragen braucht.',
            nobodyTitle: 'Fragen ohne Zielgruppe',
            nobodyText: 'Eine neu angelegte Frage wird zunächst niemandem gestellt und steht in keinem '
                + 'Profil. Die Liste zeigt das an der Zeile, damit es nicht erst auffällt, wenn jemand '
                + 'die Frage sucht.',
            optionsTitle: 'Feld-Optionen',
            optRequired: 'Pflichtfeld - Das Mitglied muss dieses Feld ausfüllen. Einzelne Zielgruppen können es anders halten.',
            optReadonly: 'Änderbar von - je Zielgruppe. Wer nur lesen darf, sieht den Wert, kann ihn aber nicht bearbeiten.',
            optNotify: 'Bei Änderung benachrichtigen - Verwalter werden informiert, wenn ein Mitglied dieses Feld ändert.',
            optOverview: 'In Übersicht anzeigen - Das Feld erscheint als Spalte in der Mitgliederliste.',
            optKeep: 'Bei Archivierung behalten - Das Feld bleibt erhalten, wenn ein Mitglied als ehemalig markiert wird.',
            typesTitle: 'Feldtypen',
            typeText: 'Text - Freies Textfeld.',
            typeNumber: 'Zahl - Nur Zahlen.',
            typeDate: 'Datum - Ein Datumsfeld.',
            typeBirthDate: 'Geburtsdatum - Ein Datumsfeld, das als Geburtsdatum gilt. Davon kann es pro Wache nur eines geben; der Typ steht erst wieder zur Auswahl, wenn du das bestehende Feld gelöscht oder umgestellt hast.',
            typeExpiryDate: 'Ablaufdatum - Ein Datum, das abläuft, etwa ein Erste-Hilfe-Kurs oder ein '
                + 'Führerschein. Eingetragen wird der letzte gültige Tag. Kurz davor steht es gelb, danach rot, '
                + 'und Ember erinnert rechtzeitig daran.',
            typeBoolean: 'Ja/Nein - Schalter.',
            typeEnum: 'Auswahl - Auswahl aus vorgegebenen Werten. Die Werte trägst du einzeln ein, einen pro Zeile; mit den Pfeilen änderst du ihre Reihenfolge.',
            typeGender: 'Geschlecht - Eine Auswahl, deren Antworten festlegen, mit welchen Pronomen Dokumente über '
                + 'das Mitglied schreiben. Neu angelegt bringt sie männlich und weiblich mit, weitere Antworten '
                + 'kommen dazu. Jede Antwort steht für er, sie, eigene Pronomen je Sprache oder den Vornamen. '
                + 'Pro Wache gibt es ein Geschlechtsfeld, das eigene oder das des Verbands. Ein bestehendes '
                + 'Auswahlfeld lässt sich zum Geschlecht umstellen; die gegebenen Antworten bleiben erhalten.',
            typeAge: 'Alter - Wird automatisch aus einem Datumsfeld berechnet. Weil niemand es einträgt, '
                + 'ist es nie Pflicht und nie gesperrt; wird ein Pflichtfeld zum Alter, entfällt die Pflicht.',
            typeSection: 'Überschrift - Kein Feld, sondern eine Zwischenüberschrift. Sie wird nach '
                + 'nichts gefragt und steht in keinem Export.',
            layoutTitle: 'Felder anordnen',
            layoutText: 'Jedes Feld hat eine Breite, die du mit einem Schieberegler einstellst: ein Viertel, ein '
                + 'Drittel, die Hälfte, zwei Drittel, drei Viertel oder die ganze Zeile. Schmale Felder '
                + 'stehen nebeneinander, solange eine Zeile sie fasst, sonst rutschen sie in die '
                + 'nächste. Auf schmalen Bildschirmen steht ohnehin jedes Feld für sich. Zusammen '
                + 'mit Überschriften wird aus einer langen Liste eine gegliederte Maske.',
            layoutPreview: 'Unter der Feldliste wählst du eine Zielgruppe und ordnest deren Formular '
                + 'direkt an: Felder ziehst du an ihren Platz und an der rechten Kante breiter oder '
                + 'schmaler. Beides gilt nur für dieses Formular, dieselbe Frage kann anderswo anders '
                + 'stehen.',
            templatesTitle: 'Feld-Vorlagen',
            templatesText: 'Wenn du noch keine Felder angelegt hast, kannst du aus vordefinierten Vorlagen wählen. Jede Vorlage erstellt ein oder mehrere Felder mit sinnvollen Voreinstellungen - zum Beispiel Adresse, Geburtsdatum, Notfallkontakt oder Jugendflamme. Führerschein, JuLeiCa und Erste Hilfe bringen ein Ablaufdatum mit. Die neuen Felder werden noch niemandem gestellt: Wem du sie stellst, legst du danach bei jedem Feld fest.',
            expiryTitle: 'Ablaufdaten',
            expiryStates: 'Ein Ablaufdatum ist gültig, läuft bald ab oder ist abgelaufen. Ab wie vielen Tagen '
                + 'vorher es als „läuft bald ab" gilt, stellst du bei „Warnen ab" ein. Dann steht es gelb, nach '
                + 'dem letzten gültigen Tag rot, immer mit ein paar Worten daneben. Am Tag danach steht dort '
                + '„gültig bis gestern", so bleibt klar, welcher Tag der letzte war. Das sieht man in der '
                + 'Mitgliederliste, auf der Seite des Mitglieds und im eigenen Profil.',
            expiryReminders: 'Bei „Erinnerungen" legst du fest, wie viele Tage vorher eine Erinnerung '
                + 'kommt. Am Tag nach dem letzten gültigen Tag kommt immer noch eine. Wer will, lässt sie '
                + 'danach alle paar Tage wiederholen, bis ein neues Datum eingetragen ist.',
            expiryRecipients: 'Erinnert werden das Mitglied, wenn es sich anmelden kann, und seine '
                + 'Erziehungsberechtigten. Die Mitgliederverwaltung bekommt auf Wunsch eine gesammelte '
                + 'Erinnerung pro Feld, die direkt zur gefilterten Mitgliederliste führt.',
            expiryFilter: 'In der Mitgliederliste filterst du die Spalte eines Ablaufdatums nach gültig, '
                + 'läuft bald ab, abgelaufen oder leer. So findest du mit einem Filter alle, deren Kurs '
                + 'bald ausläuft, und kannst ihn wie jeden anderen Filter speichern.',
            tip: 'Überlege dir vorher gut, welche Fragen du brauchst. Angeordnet wird unten je '
                + 'Zielgruppe, direkt am Formular.',
        },
        membersCreate: {
            title: 'Mitglied anlegen',
            subtitle: 'Neue Mitglieder zur Wache einladen.',
            howTo: 'Wie lege ich ein neues Mitglied an?',
            howToText: 'Du kannst neue Mitglieder in mehreren Schritten anlegen. Wie ein Formular, das du Seite für Seite ausfüllst:',
            step1: 'Schritt 1: Rolle wählen',
            roleMember: 'Mitglied - Ein normales Mitglied der Wache (z.B. ein Kind oder Jugendlicher).',
            roleMemberManager: 'Erziehungsberechtigter - Jemand, der andere Mitglieder verwaltet (z.B. ein Elternteil).',
            roleTeam: 'Team - Ein Teammitglied mit erweiterten Rechten (z.B. ein Betreuer).',
            step2: 'Schritt 2: Persönliche Daten',
            step2Text: 'Trage Vorname, Nachname und E-Mail ein. Das Konto wird sofort angelegt und die '
                + 'Person bekommt eine E-Mail mit einem Link, um ihr Passwort zu setzen. Bis das '
                + 'geschehen ist, steht in der Mitgliederliste ein Symbol neben dem Namen: ein '
                + 'Papierflieger, wenn jemand erreichbar ist, und darauf kannst du klicken, um die '
                + 'Mail erneut zu senden. Eine Sanduhr steht dort, wenn es niemanden gibt, dem die '
                + 'Mail zugestellt werden könnte, und dann hilft nur eine nachgetragene Adresse.',
            findTitle: 'Eine Person mit Konto über ihren Namen finden',
            findText: 'Hat die Person schon ein Konto auf dieser Instanz, suchst du sie oben über ihren Namen. Ihre Adresse brauchst du dafür nicht. Groß- und Kleinschreibung und Akzente spielen keine Rolle. Ein Wort braucht mindestens drei Buchstaben.',
            findWho: 'Gefunden werden Personen, die mit dir eine Wache oder einen Verband teilen. Alle anderen findest du erst, wenn sie „Für alle Wachen auffindbar“ eingeschaltet haben. Ihre Adresse siehst du nie.',
            findAsk: 'Die ausgewählte Person wird gefragt, ob sie ihr Konto verknüpfen möchte. Bis sie zustimmt, hat das Mitglied kein Konto. Manche Personen sind ausgegraut: Sie sind schon an der Wache, wurden schon gefragt oder haben vor Kurzem abgelehnt. Dieselbe Person lässt sich höchstens einmal am Tag einladen.',
            findExampleName: 'Anna Schmidt',
            findExampleStation: 'Wache Nord',
            findExampleOther: 'Jonas Becker',
            step2NoLogin: 'Für Mitglieder ohne eigenen Zugang (z.B. kleine Kinder) kannst du „Kann sich anmelden" deaktivieren. Diese Mitglieder werden dann über ihren Erziehungsberechtigter verwaltet.',
            oneTimePasswordTitle: 'Ohne Mailserver: das Einmalpasswort',
            oneTimePasswordText: 'Hat deine Instanz keinen Mailserver, kommt keine Mail mit Link an. Dann zeigt dir der Assistent den Schalter „Einmalpasswort erstellen". Ist er an, zeigt Ember nach dem Anlegen die Zugangsdaten.',
            oneTimePasswordHandOver: 'Kopiere oder drucke die Zugangsdaten und gib sie der Person selbst. Sie sind nur einmal zu sehen. Beim ersten Anmelden wählt die Person ein eigenes Passwort.',
            oneTimePasswordShared: 'Gehört die Adresse schon zu einem Konto einer anderen Wache, wird kein Einmalpasswort erstellt. Ember zeigt dir dann, warum. Hier hilft die Administration der Instanz.',
            step3: 'Schritt 3: Profilfelder',
            step3Text: 'Fülle die Profilfelder aus. Pflichtfelder sind mit einem * markiert.',
            step4: 'Schritt 4: Gruppen',
            step4Text: 'Wähle aus, zu welchen Gruppen das neue Mitglied gehören soll.',
            step4Rules: 'Gruppen, die nur andere Mitgliedstypen aufnehmen, werden hier nicht angeboten. Aus einem '
                + 'Gruppenset kannst du nur eine Gruppe wählen.',
            step4RuleGroups: 'Gruppen, die ihre Mitglieder aus einer Regel bekommen, fehlen hier ebenfalls, denn '
                + 'wer in ihnen ist, bestimmt die Regel.',
            step5: 'Schritt 5: Erziehungsberechtigter (bei Mitgliedern)',
            step5Text: 'Weise dem Mitglied einen Verwalter zu - jemanden, der die Daten pflegen darf. Du kannst einen bestehenden Verwalter wählen oder einen neuen erstellen.',
            step6: 'Schritt 6: Fertig',
            step6Text: 'Das Mitglied wurde angelegt. Du kannst jetzt ein weiteres Mitglied anlegen oder zur Mitgliederliste zurückkehren.',
            importTitle: 'Viele Mitglieder auf einmal?',
            tip: 'Du kannst auch viele Mitglieder gleichzeitig per CSV-Import anlegen. Den Link dazu findest du auf dieser Seite.',
        },
        membersList: {
            title: 'Mitgliederliste',
            subtitle: 'Alle Mitglieder der Wache auf einen Blick.',
            whatIs: 'Die Mitgliederliste',
            whatIsText: 'Hier siehst du alle Mitglieder deiner Wache in einer Tabelle. Du kannst sie sortieren, filtern und durchsuchen.',
            tabsTitle: 'Tabs',
            tabAll: 'Alle - Zeigt alle Mitglieder.',
            tabTrial: 'Probe - Nur Probemitglieder.',
            tabMember: 'Mitglieder - Nur reguläre Mitglieder.',
            tabManager: 'Erziehungsberechtigter - Nur Erziehungsberechtigter (z.B. Eltern).',
            tabTeam: 'Team - Nur Teammitglieder.',
            tabManagerRole: 'Leitung - Nur Leitungsmitglieder.',
            exampleTitle: 'So sieht die Mitgliederliste aus',
            searchTitle: 'Suche & Filter',
            searchText: 'Oben gibt es ein Suchfeld - tippe einen Namen oder eine E-Mail ein, um Mitglieder zu finden. Du kannst auch nach bestimmten Spalten filtern.',
            searchDates: 'Datumsspalten filtern über ganze Jahre und Monate, die sich bis auf den Tag aufklappen lassen, dazu ein Zeitraum „Ab" (einschließlich) und „Vor" (ausschließlich). Bei einem Geburtsdatum steht hinter dem Datum das aktuelle Alter, und der Filter grenzt zusätzlich nach aktuellem Alter und nach Kalenderalter ein, dem Alter am 31. Dezember: „Mindestens" schließt den Wert ein, „Unter" schließt ihn aus.',
            searchSave: 'Häufig genutzte Filter kannst du speichern und später mit einem Klick wieder laden.',
            columnsTitle: 'Spalten anpassen',
            columnsText: 'Klicke auf Spalten, um zusätzliche Profilfelder als Spalten in der Tabelle anzuzeigen, auch „Beigetreten am“. Dein Browser merkt sich die Auswahl, für jeden Reiter getrennt. Jede Spalte filtert passend zu ihrem Inhalt: Zahlen über einen Bereich, Auswahlfelder über ihre Optionen, Daten über Jahre, Monate und Tage.',
            exportTitle: 'Export',
            exportText: 'Du kannst die Mitgliederliste als CSV-Datei exportieren. Wähle die Mitglieder und Spalten aus, die du exportieren möchtest.',
            tip: 'Klicke auf einen Namen, um die Detailseite des Mitglieds zu öffnen.',
        },
        membersGroups: {
            rulesTitle: 'Mitglieder nach Regel',
            rulesText: 'Statt die Mitglieder von Hand zu pflegen, kann eine Gruppe sie aus einer Regel nehmen. '
                + 'Stell dazu bei der Gruppe unter „Mitglieder“ auf „Nach Regel“. Die Regel besteht aus Blöcken '
                + '(„Alle treffen zu“, „Mindestens eine trifft zu“, „Keine trifft zu“) mit Bedingungen darin, '
                + 'Blöcke lassen sich auch ineinander setzen.',
            rulesChecks: 'Eine Bedingung schaut auf eine Gruppe, einen Tag, den Mitgliedstyp, die Dauer der '
                + 'Mitgliedschaft, das Alter oder ein Feld des Profils. Was sich vergleichen lässt, richtet sich nach '
                + 'dem Feld: Ja oder nein, eine Auswahl, Zahlen, Texte und Daten, bei einem Ablaufdatum auch, ob es '
                + 'bald abläuft.',
            rulesDates: 'Bedingungen auf ein Datum rechnen ab heute oder ab einem festen Tag, etwa „ist am 1. Januar '
                + 'mindestens 10 Jahre alt“.',
            rulesRuns: 'Die Vorschau zeigt, wer heute passt, wer dazukommt und wer herausfällt, bevor du die Regel '
                + 'speicherst. Danach passt Ember die Mitglieder an, sobald sich Daten ändern, und spätestens jede '
                + 'halbe Stunde, damit etwa ein Geburtstag die Gruppe von selbst ändert. Solange eine Regel gilt, '
                + 'lassen sich die Mitglieder nicht von Hand ändern; Gruppen mit Regel tragen dafür ein eigenes Zeichen.',
            rulesLimits: 'Eine Gruppe in einem Gruppenset oder eine, die beim Beitritt vergeben wird, kann keine '
                + 'Regel haben. Vergibt die Gruppe Berechtigungen, brauchst du diese Berechtigungen selbst, um ihre '
                + 'Regel zu speichern, und ebenso, um Gruppen oder Tags zu ändern, nach denen ihre Regel fragt. Wer '
                + 'Felder, das Alter oder die Dauer der Mitgliedschaft in Regeln nutzt, braucht das Recht, Mitglieder zu '
                + 'sehen, und bekommt nur die Felder angeboten, '
                + 'die er selbst sehen darf. Eine Gruppe, die Berechtigungen vergibt, kann nur Felder lesen, die für '
                + 'alle, denen sie gestellt werden, schreibgeschützt sind: sonst könnte sich jeder mit seiner eigenen '
                + 'Antwort selbst Rechte geben. Felder des Verbands gehen dafür gar nicht, weil der Verband sie '
                + 'immer beschreiben kann. Wer eine solche Antwort ändert, braucht die Berechtigungen der Gruppe '
                + 'selbst. Jeder Block einer Regel braucht mindestens eine Bedingung.',
            rulesExampleTitle: 'Beispiel: JuLeiCa läuft bald ab',
            title: 'Gruppen',
            subtitle: 'Mitglieder in Gruppen organisieren.',
            whatIs: 'Was sind Gruppen?',
            whatIsText: 'Gruppen helfen dir, Mitglieder zu organisieren - zum Beispiel nach Alter, Abteilung oder Funktion. Beispiele: „Anfänger", „Fortgeschrittene", „Betreuer".',
            createTitle: 'Gruppen erstellen und bearbeiten',
            create: 'Klicke auf Neue Gruppe, um eine Gruppe zu erstellen.',
            select: 'Wähle eine Gruppe aus, um ihre Mitglieder zu sehen und zu bearbeiten.',
            addMember: 'Über Mitglied hinzufügen fügst du Personen zur Gruppe hinzu.',
            rolesTitle: 'Gruppenrollen',
            rolesText: 'Als Verwalter kannst du einer Gruppe Rollen zuweisen. Alle Mitglieder dieser Gruppe erhalten dann automatisch diese Rollen.',
            exampleTitle: 'So sieht die Gruppenverwaltung aus',
            permissionsExampleTitle: 'Berechtigungen einer Gruppe',
            permissionsHint: 'Alle Mitglieder dieser Gruppe erhalten die hier gewählten Berechtigungen automatisch.',
            colorTitle: 'Gruppenfarbe',
            colorText: 'Jede Gruppe kann eine eigene Farbe haben. Die Farbe erscheint als kleiner Punkt neben dem Gruppennamen.',
            convertTitle: 'Gruppe zu Tag umwandeln',
            convertText: 'Wenn du eine Gruppe nicht mehr als Gruppe brauchst, kannst du sie in einen Tag umwandeln. Die Mitglieder bleiben erhalten, aber die Berechtigungen gehen verloren.',
            joinRightsTitle: 'Wer Mitglieder in eine Gruppe aufnehmen darf',
            joinRightsText: 'Wer in eine Gruppe kommt, bekommt ihre Berechtigungen. Deshalb kannst du nur in '
                + 'Gruppen aufnehmen, deren Berechtigungen du selbst hast. Bei Gruppen mit Berechtigungen fragt Ember '
                + 'außerdem kurz nach deinem zweiten Faktor. Dasselbe gilt, wenn du eine solche Gruppe löschst oder '
                + 'in einen Tag umwandelst, denn dann verlieren alle in ihr diese Berechtigungen.',
            setsTitle: 'Gruppensets',
            setsText: 'Ein Gruppenset fasst Gruppen zusammen, von denen ein Mitglied nur in einer sein kann, zum '
                + 'Beispiel die Stufen einer Ausbildung. Lege das Set unter der Gruppenliste bei Gruppensets an und '
                + 'wähle es dann beim Bearbeiten der Gruppe aus.',
            setsDelete: 'Löschst du ein Gruppenset, bleiben seine Gruppen und ihre Mitglieder erhalten.',
            setsExampleTitle: 'So sehen die Gruppensets aus',
            moveTitle: 'Mitglieder verschieben',
            moveText: 'Fügst du jemanden zu einer Gruppe hinzu, der schon in einer anderen Gruppe desselben Sets ist, '
                + 'steht diese Gruppe neben dem Namen. Ember fragt dann, ob das Mitglied verschoben werden soll.',
            bindingTitle: 'Gruppen für bestimmte Mitgliedstypen',
            bindingText: 'Beim Bearbeiten einer Gruppe kannst du festlegen, welche Mitgliedstypen hinein dürfen, zum '
                + 'Beispiel nur Team und Manager. Ist nichts ausgewählt, darf jeder Mitgliedstyp in die Gruppe.',
            bindingExampleTitle: 'Gruppenset und Mitgliedstypen im Gruppenformular',
            conflictTitle: 'Wenn Mitglieder nicht passen',
            conflictText: 'Passen Mitglieder nicht zu den gewählten Mitgliedstypen, nennt das Formular sie schon '
                + 'beim Auswählen, und der Knopf „Speichern und aus der Gruppe nehmen" nimmt sie beim Speichern '
                + 'aus der Gruppe. Sind Mitglieder in mehreren Gruppen eines neuen Sets, zeigt Ember sie '
                + 'mit einem Link zu ihrem Profil. Dort entscheidest du, in welcher Gruppe sie bleiben.',
            tip: 'Gruppen werden auch für Anwesenheitsvorlagen, Sichtbarkeitseinschränkungen bei Neuigkeiten und Terminen sowie für gruppenspezifische Profilfelder verwendet.',
        },
        documentTemplates: {
            title: 'Dokumentvorlagen',
            subtitle: 'Briefe und PDFs, aus denen Ember Dokumente für Mitglieder erstellt',
            whatIs: 'Wofür Vorlagen da sind',
            whatIsText: 'Eine Vorlage ist ein Brief mit Briefkopf und Text, in dem Platzhalter für die Daten eines '
                + 'Mitglieds stehen: Name, Geburtsdatum, Mitglied seit, Profilfelder, Erziehungsberechtigte und die '
                + 'Wache. Daraus erstellt Ember für ein Mitglied ein fertiges PDF, zum Beispiel eine '
                + 'Teilnahmebescheinigung.',
            whatIsPdfText: 'Eine PDF-Vorlage ist ein fertiges Formular, etwa eine Einverständniserklärung. Du lädst '
                + 'es als PDF hoch und setzt Felder auf seine Seiten. Ember füllt sie für jedes Mitglied aus, das '
                + 'Formular selbst bleibt unverändert.',
            whatIsText2: 'Jedes erstellte Dokument landet in den Dokumenten des Mitglieds. Ember merkt sich, aus '
                + 'welcher Fassung der Vorlage es stammt und wessen Daten darin stehen.',
            generateTitle: 'Ein Dokument erstellen',
            generateText: 'Auf der Seite eines Mitglieds öffnest du im Reiter Dokumente „Dokument erstellen", '
                + 'wählst die Vorlage und siehst sofort eine Vorschau. Mit „Erstellen" wird das PDF abgelegt. Unter '
                + 'Dokumente → Ablage gibt es „Dokument erstellen" auch, dort wählst du zusätzlich das Mitglied.',
            missingText: 'Fehlen Angaben, nennt Ember sie vor dem Erstellen. Du kannst trotzdem erstellen, die '
                + 'Lücken stehen dann als Linien zum Ausfüllen im Dokument. Vorlagen für Termine stehen beim '
                + 'Erstellen für ein Mitglied nicht zur Wahl, ihnen fehlen ohne Termin die Angaben.',
            issuerText: 'Nennt das Dokument eine ausstellende Person, zeigt der Dialog, wen die Vorlage dafür '
                + 'vorsieht. Mit „Andere ausstellende Person" wählst du für dieses eine Dokument ein anderes '
                + 'Mitglied der Wache und seine Funktion, die Vorschau zeigt sie sofort. Die Vorlage bleibt, wie sie '
                + 'ist. Beim Erstellen für mehrere Mitglieder geht das genauso, nach der ersten Vorschau, und gilt dann '
                + 'für die ganze Erstellung. Selbst erstellte und mitzubringende Dokumente stellt immer die Person '
                + 'der Vorlage aus.',
            selfServiceTitle: 'Selbst erstellen lassen',
            selfServiceText: 'Ist eine Vorlage zum Selbst-Erstellen freigegeben, finden Mitglieder sie unter Dokumente → '
                + 'Selbst erstellen. Erziehungsberechtigte wählen dort oben das Kind, für das sie erstellen. Das '
                + 'erstellte Dokument steht danach unter Meine Dokumente, je Person in einem eigenen Reiter. Fehlen Angaben im '
                + 'Profil, erklärt Ember, welche, und erstellt erst, wenn sie eingetragen sind.',
            cooldownText: 'Damit niemand dasselbe Dokument ständig neu erstellt, hat jede Vorlage eine Wartezeit, '
                + 'normal 30 Tage. Danach ist es wieder möglich, und Ember zeigt bis dahin das Datum an.',
            associationTitle: 'Vorlagen des Verbands',
            associationText: 'Gehört die Wache zu einem Verband, stehen dessen Vorlagen mit dem Zeichen „Vom Verband" '
                + 'in der Liste. Die Wache erstellt sie für ihre Mitglieder wie eigene Vorlagen, geändert werden sie '
                + 'nur im Verband. Platzhalter wie der Name der Wache füllt Ember mit den Daten der Wache des Mitglieds.',
            associationSelfServiceText: 'Ob Mitglieder eine Vorlage des Verbands selbst erstellen, entscheidet die '
                + 'Wache: Ein Klick auf die Vorlage öffnet die Einstellung, dort schaltet sie das Selbst-Erstellen ein '
                + 'und wählt, für wen. Das geht nur, wenn der Verband die Vorlage dafür anbietet.',
            listTitle: 'Die Liste der Vorlagen',
            listText: 'Jede Vorlage steht als Kachel mit einem Bild ihrer ersten Seite da, die Platzhalter mit ihrem '
                + 'Namen statt mit Daten. Abzeichen zeigen die Art und jede Einstellung, die an ist: rechtlich, für '
                + 'Termine, Selbst erstellen, vom Verband, archiviert. Eine Vorlage für Finanzdokumente trägt ein '
                + 'gelbes Abzeichen mit ihrer Art: Rechnung, Zuwendungsbestätigung oder Sammelbestätigung. Die Liste beginnt mit den Vorlagen, aus denen '
                + 'an dieser Wache zuletzt ein Dokument erstellt wurde. Oben suchst du nach dem Namen, filterst nach '
                + 'Brief oder PDF und sortierst nach Name oder Datum, immer über alle Vorlagen und nicht nur über die '
                + 'gerade gezeigte Seite.',
            listPickerText: 'Wo eine Vorlage gewählt wird, beim Erstellen für ein Mitglied, für viele Mitglieder und '
                + 'bei den mitzubringenden Dokumenten eines Termins, öffnet sich dieselbe Auswahl mit Kacheln, Suche '
                + 'und Seiten. Die Lupe auf einer Kachel zeigt die erste Seite groß. Bei einem Termin markierst du '
                + 'mehrere Vorlagen und übernimmst sie zusammen. Unter Selbst erstellen stehen die Vorlagen oben, die '
                + 'zuletzt für dieses Mitglied selbst erstellt wurden.',
            duplicateTitle: 'Vorlage duplizieren',
            duplicateText: '„Duplizieren" auf der Kachel einer Vorlage oder im Editor legt eine Kopie mit dem Namen '
                + '„Kopie von …" an und öffnet sie im Editor. Die Kopie übernimmt alles, was gespeichert ist: Brief '
                + 'oder PDF mit Feldern, Ablage, Selbst-Erstellen mit Wartezeit und Zielgruppe. Sie beginnt bei '
                + 'Version 1. Erstellte Dokumente und Termine bleiben bei der alten Vorlage.',
            duplicateAssociationText: 'Auch eine Vorlage des Verbands lässt sich duplizieren. Die Kopie gehört dann '
                + 'der Wache, die sie frei ändern kann. Bilder aus den Medien des Verbands fehlen in der Kopie, bis du '
                + 'sie ersetzt. Ember weist nach dem Duplizieren darauf hin.',
            archiveTitle: 'Archivieren statt löschen',
            archiveText: 'Vorlagen werden nicht gelöscht, sondern archiviert. Eine archivierte Vorlage erstellt '
                + 'nichts mehr, bleibt aber für die Dokumente erhalten, die aus ihr entstanden sind. Mit „Wieder '
                + 'verwenden" holst du sie zurück.',
            rightsTitle: 'Wer was darf',
            rightsText: 'Vorlagen schreiben darf, wer „Dokumentvorlagen" hat. Für ein Mitglied erstellen darf, wer '
                + '„Mitgliederdokumente verwalten" hat. „Dokumente" umfasst beides.',
            tip: 'Lege eine Vorlage einmal sauber an, mit Briefkopf und Logo. Danach ist jede Bescheinigung ein Klick.',
            forAppointmentsTitle: 'Vorlagen für Termine',
            forAppointmentsText: 'Ist eine Vorlage „Für Termine", kann ein Termin sie als mitzubringendes Dokument '
                + 'verlangen. Nur dann bietet der Editor die Angaben des Termins als Platzhalter an: Name, Beginn, Ende, '
                + 'Ort und Treffpunkt. Der Ort ist, wo der Termin stattfindet, etwa für eine Fotoerlaubnis. Der Treffpunkt '
                + 'ist der Ort, den auch das Kalenderabo zeigt, und ohne eigenen Treffpunkt wieder der Ort. '
                + 'Eine solche Vorlage ist immer ein rechtliches Dokument.',
            financeText: 'Wer die Finanzen einrichtet, legt unter „Art der Vorlage“ fest, ob eine Vorlage Rechnungen, '
                + 'Zuwendungsbestätigungen oder Sammelbestätigungen erstellt. Je Art ist eine Vorlage in Gebrauch, '
                + 'und aus ihr entstehen alle Dokumente dieser Art. Sie erstellt Dokumente ohne Mitglied, bietet die '
                + 'Werte unter „Finanzen“ an und wird nicht zum Selbstausstellen, für Termine oder als Schritt eines '
                + 'Ablaufs angeboten. Ändern, archivieren und kopieren kann eine solche Vorlage nur, wer die Finanzen '
                + 'einrichtet; alle anderen sehen sie nur an, mit einem Hinweis darauf.',
        },
        documentSelfService: {
            title: 'Selbst erstellen',
            subtitle: 'Dokumente aus den Vorlagen der Wache für dich und deine Kinder erstellen',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier stehen die Vorlagen, die die Wache zum Selbst-Erstellen freigegeben hat, etwa eine '
                + 'Teilnahmebescheinigung. Ein erstelltes Dokument wird bei der Person abgelegt und steht danach unter '
                + 'Meine Dokumente.',
            createTitle: 'Ein Dokument erstellen',
            createText: 'Klicke bei einer Vorlage auf „Erstellen“. Damit dasselbe Dokument nicht ständig neu entsteht, '
                + 'hat jede Vorlage eine Wartezeit; bis dahin steht dort das Datum, ab dem es wieder geht.',
            missingText: 'Fehlen Angaben im Profil, nennt die Vorlage sie, und das Dokument lässt sich erst erstellen, '
                + 'wenn sie eingetragen sind.',
            childrenTitle: 'Für Kinder',
            childrenText: 'Erziehungsberechtigte sehen oben einen Reiter je Person: „Meine“ und eines für jedes Kind. '
                + 'Die Vorlagen und Wartezeiten gelten je Person.',
            tip: 'Steht hier nichts, hat die Wache gerade keine Vorlage zum Selbst-Erstellen freigegeben.',
        },
        documentFonts: {
            title: 'Schriftarten',
            subtitle: 'Eigene Schriften für die Dokumentvorlagen der Wache',
            whatIs: 'Wofür Schriftarten da sind',
            whatIsText: 'Ohne eigene Schrift druckt Ember Dokumente in der Standardschrift Berlin Type. Hier lädst '
                + 'du die Schrift eurer Briefe hoch, zum Beispiel die Hausschrift des Verbands. Danach kann jede '
                + 'Vorlage sie verwenden.',
            defaultText: 'Berlin Type ist die Schrift des Landes Berlin und für alle frei nutzbar. Ember lädt sie '
                + 'beim Start selbst herunter. Gelingt das nicht, druckt Ember in Liberation Sans. Berlin Type hat '
                + 'keinen kursiven Schnitt, kursiver Text erscheint deshalb in Liberation Sans. In der '
                + 'Schriftauswahl einer Vorlage heißt sie „Standard".',
            builtInText: 'Ohne etwas hochzuladen, stehen jeder Vorlage mitgelieferte Schriften zur Verfügung: '
                + 'Liberation Sans, Liberation Serif und Liberation Mono für Briefe und PDF-Vorlagen, dazu '
                + 'Libertinus Serif, New Computer Modern und DejaVu Sans Mono nur für Briefe. In der Schriftauswahl '
                + 'tragen sie die Herkunft „Mitgeliefert". Sie lassen sich nicht löschen und belegen keinen '
                + 'Speicherplatz.',
            reachText: 'Vorlagen der Wache sehen ihre eigenen Schriften, die des Verbands, die der Instanz und die '
                + 'mitgelieferten. Gibt es eine Schrift mit demselben Namen an mehreren Stellen, gilt die eigene der '
                + 'Wache, dann die des Verbands, dann die der Instanz und zuletzt die mitgelieferte.',
            uploadTitle: 'Eine Schrift hochladen',
            uploadText: 'Wähle die Schriftdatei (.ttf oder .otf), gib den Familiennamen ein und wähle den Schnitt: '
                + 'normal, fett, kursiv oder fett kursiv. Jeder Schnitt ist eine eigene Datei unter demselben '
                + 'Familiennamen.',
            licenceText: 'Beim Hochladen bestätigst du, dass ihr die Schrift für eure Dokumente verwenden und sie im '
                + 'Vorlageneditor allen zeigen dürft, die Vorlagen bearbeiten. Schriften, deren Lizenz das Einbetten '
                + 'in Dokumente verbietet, nimmt Ember nicht an.',
            webText: 'Zu jedem Schnitt kannst du eine Webfassung hochladen, als WOFF2, WOFF, .ttf oder .otf. Viele '
                + 'Schriften gibt es mit einer eigenen Lizenz für Webseiten. Der Vorlageneditor zeigt den Schnitt dann '
                + 'in der Webfassung, Dokumente drucken weiter mit der hochgeladenen Schriftdatei. Die Webfassung '
                + 'zählt zum Speicherplatz, lässt sich ersetzen und entfernen und verschwindet mit ihrem Schnitt.',
            useTitle: 'Eine Schrift verwenden',
            useText: 'Im Editor eines Briefs wählst du unter Seite je eine Schrift für Text, Kopfzeile und '
                + 'Fußzeile. Bei einer PDF-Vorlage wählst du für jedes Textfeld Schrift und Schnitt. Fehlt einer '
                + 'Schrift ein Zeichen, druckt Ember es in Liberation Sans.',
            previewText: 'Jede Schriftauswahl zeigt neben dem Namen und der Herkunft einer Schrift eine Zeile '
                + 'Beispieltext, die der Server in ihr zeichnet, so wie sie im Dokument steht. Dieselbe Zeile steht '
                + 'auf dieser Seite bei jeder Schrift. Die Schriftdateien selbst lädt nur der Editor einer Vorlage, '
                + 'solange du darin arbeitest, damit der Text dort in seiner Schrift erscheint. Libertinus Serif, '
                + 'New Computer Modern und DejaVu Sans Mono haben keine Datei, die Ember weitergeben kann. Im '
                + 'Editor stehen sie deshalb nur mit ihrem Namen.',
            deleteTitle: 'Eine Schrift löschen',
            deleteText: 'Solange eine Vorlage in Gebrauch eine Schrift verwendet, lässt sie sich nicht löschen. '
                + 'Ember nennt dann die Vorlagen. Archivierte Vorlagen halten keine Schrift fest.',
            tip: 'Lade alle vier Schnitte einer Schrift hoch. Fehlt einer, druckt Ember dort den normalen Schnitt.',
        },
        documentTemplateUse: {
            title: 'Vorlage des Verbands',
            subtitle: 'Wie die Wache eine Vorlage ihres Verbands verwendet',
            whatIs: 'Was die Wache hier festlegt',
            whatIsText: 'Die Vorlage gehört dem Verband und wird dort geschrieben. Die Verwaltung der Wache erstellt '
                + 'sie für Mitglieder auf deren Seite. Hier legt die Wache fest, für wen die Vorlage gilt, ob ihre '
                + 'Mitglieder sie selbst erstellen und wer ihre Dokumente an der Wache ausstellt.',
            selfServiceTitle: 'Für wen und selbst erstellen lassen',
            selfServiceText: '„Für wen“ legt fest, für welche Mitglieder die Vorlage überhaupt erstellt wird: von der '
                + 'Verwaltung, in Serien, vor Ort, bei Terminen und von den Mitgliedern selbst. Ohne Auswahl gilt sie für '
                + 'alle, sonst nur für die gewählten Gruppen, Mitgliedsarten, Tags oder Personen. Mit dem Schalter '
                + 'erscheint sie bei diesen Mitgliedern unter Selbst erstellen. Die Wartezeit legt der Verband fest.',
            offeredText: 'Bietet der Verband die Vorlage nicht zum Selbst-Erstellen an, bleibt die Einstellung ohne '
                + 'Wirkung, bis er es tut.',
            issuerTitle: 'Ausstellende Person',
            issuerText: 'Der Verband hat keine eigenen Mitglieder, deshalb wählt die Wache hier, wer die Dokumente '
                + 'der Vorlage an der Wache ausstellt, und dessen Funktion. Name und Funktion füllen die Platzhalter '
                + 'der ausstellenden Person, auch in selbst erstellten Dokumenten. Ist niemand gewählt, fehlen sie.',
        },
        documentTemplateEditor: {
            title: 'Vorlage bearbeiten',
            subtitle: 'Kopfzeile, Text, Fußzeile, PDF-Felder, Platzhalter und Pronomen einer Dokumentvorlage',
            generalTitle: 'Allgemein',
            generalText: 'Hier gibst du der Vorlage einen Namen und legst fest, unter welchem Titel und Dateinamen '
                + 'die Dokumente abgelegt werden, mit welchen Tags, ob sie die Mitgliedschaft überdauern und ob sie '
                + 'vor dem Mitglied verborgen sind.',
            legalText: 'Ein rechtliches Dokument nennt Mitglieder nur mit ihrem amtlichen Namen. Den Rufnamen bietet '
                + 'der Editor dann nicht an, und Ember erstellt kein rechtliches Dokument, das ihn enthält.',
            financeTitle: 'Vorlagen für Rechnungen und Zuwendungsbestätigungen',
            financeKindText: 'Die erste Wahl unter Allgemein ist die Art der Vorlage: Dokument für Mitglieder, Rechnung, '
                + 'Zuwendungsbestätigung oder Sammelbestätigung. Die drei Finanzarten wählt nur, wer die Finanzen '
                + 'einrichtet; alle anderen sehen die Wahl nur bei einer Vorlage, die schon eine Finanzart hat.',
            financeOneText: 'Je Finanzart ist in der Organisation genau eine Vorlage in Gebrauch, und aus ihr entstehen alle '
                + 'Dokumente dieser Art. Eine Art, die schon eine andere Vorlage hat, ist ausgegraut. Darunter steht, '
                + 'welche Vorlage sie hat, mit einem Link dorthin. Willst du sie ersetzen, archiviere die alte Vorlage zuerst.',
            financePositionsText: 'In einer Vorlage für Rechnungen gibt es im Hauptteil den Baustein „Positionen“. Er '
                + 'druckt die Positionen der Rechnung als Tabelle mit Menge, Einheit, Einzelpreis, Steuersatz und Betrag, '
                + 'darunter Nettobetrag, Umsatzsteuer je Steuersatz und Gesamtbetrag. Berechnet die Rechnung keine '
                + 'Umsatzsteuer, entfallen die Spalte für den Steuersatz und die Steuerzeilen. Im Editor zeigt er '
                + 'Beispielpositionen; einzustellen gibt es nichts. In anderen Vorlagen und in Kopf- und Fußzeile steht '
                + 'er nicht zur Wahl.',
            financeHiddenText: 'Ein Finanzdokument gehört zu keinem Mitglied und wird nie unterschrieben. Für eine '
                + 'Finanzart blendet der Editor deshalb aus, was nur für Dokumente von Mitgliedern gilt: Tags, für '
                + 'Termine, rechtlich, Aufbewahren, Verbergen, den Reiter für Zielgruppe und Selbst-Erstellen und die '
                + 'Einstellungen zum Unterschreiben. Unterschriftszeilen, Unterschriftsfelder und Zeilen zum Ausfüllen '
                + 'sind in einer solchen Vorlage nicht erlaubt; ein Hinweis zeigt sie an, bevor du speicherst.',
            issuerTitle: 'Ausstellende Person',
            issuerText: 'Unter Allgemein wählst du, wer die Dokumente der Vorlage ausstellt: ein aktuelles Mitglied '
                + 'der Wache und seine Funktion, etwa „Jugendfeuerwehrwartin". Die Platzhalter „Ausstellende Person: '
                + 'Name" und „Ausstellende Person: Funktion" stehen im eigenen Bereich Ausstellende Person. Sie füllen '
                + 'sich in jedem Dokument der Vorlage mit dem amtlichen Namen und der Funktion, auch in selbst '
                + 'erstellten. Die Unterschriftszeile der ausstellenden Person gehört ebenfalls dieser Person.',
            issuerMissingText: 'Ist niemand gewählt, oder ist die gewählte Person kein Mitglied der Wache mehr, '
                + 'fehlen Name und Funktion: Die Vorschau nennt sie als fehlend, Selbst-Erstellen wartet, bis jemand '
                + 'gewählt ist, und die Verwaltung erstellt mit Linien zum Ausfüllen. Wird die Person gelöscht, ist '
                + 'in der Vorlage niemand mehr gewählt. Beim Duplizieren an derselben Wache bleibt die ausstellende '
                + 'Person erhalten.',
            issuerAssociationText: 'Der Verband hat keine eigenen Mitglieder. Für seine Vorlagen wählt jede Wache '
                + 'die ausstellende Person selbst, dort, wo sie die Vorlage freischaltet.',
            letterheadTitle: 'Brief, Kopf- und Fußzeile',
            letterheadText: 'Unter Brief stehen Kopfzeile, Text und Fußzeile so untereinander wie auf dem Papier. '
                + 'Alle drei bestehen aus Zeilen mit Spalten, wie die Seiten der Wache: bis zu drei im Text, '
                + 'bis zu vier in Kopf- und Fußzeile. Eine Spalte '
                + 'hält einen Text, ein Bild aus der Mediathek oder das Logo der Wache, eine Trennlinie mit oder '
                + 'ohne Beschriftung, einen Abstand, oder mehrere davon untereinander. Die Breite einer Spalte '
                + 'ziehst du am Rand oder gibst sie im Menü ein. Über „Linien zwischen den Spalten" im Menü einer '
                + 'Zeile steht zwischen ihren Spalten je eine senkrechte Linie. Soll nur zwischen zwei Spalten eine '
                + 'Linie stehen, setze dort eine Trennlinie als eigene Spalte und schalte „Senkrechte Linie“ ein. '
                + 'Sie ist so hoch wie die Zeile, ihre Spalte bleibt als Abstand um die Linie. Kopf- und Fußzeile zeigen sich, wie '
                + 'sie gedruckt werden, und öffnen sich zum Bearbeiten per Klick.',
            pageText: 'Unter Seite stellst du die Ränder und die Schriftgröße ein. Der Rand oben ist der Abstand '
                + 'vom Papierrand bis zur Kopfzeile, der Rand unten der Abstand von der Fußzeile bis zum Papierrand. '
                + 'Der Text rückt so weit nach innen, wie Kopf- und Fußzeile hoch sind, mit einem festen Abstand '
                + 'von 8 mm dazwischen. So bleibt auch eine hohe Kopf- oder Fußzeile ganz auf dem Blatt. Dort '
                + 'wählst du auch die Schriften für Text, '
                + 'Kopf- und Fußzeile. Die Auswahl zeigt jede Schrift mit ihrer Herkunft und einer Zeile Beispieltext. '
                + 'Text, Kopf- und Fußzeile erscheinen im Editor in der gewählten Schrift.',
            bodyTitle: 'Text, Platzhalter und Sichtbarkeit',
            bodyText: 'Einen Text schreibst du im gewohnten Editor. Darüber stehen die Bereiche der Platzhalter, '
                + 'etwa Mitglied, Pronomen oder Wache. Wähle einen Bereich und klicke dich weiter, zum Beispiel '
                + 'Mitglied › Profil › Medizinisches › Allergien, oder suche direkt nach einem Feld. Ein Klick setzt '
                + 'das Feld an der Stelle des Cursors ein. Im Text erscheint es als farbiges Feld mit seinem Namen. '
                + 'Bei Titel, Dateiname und PDF-Feldern öffnet „Platzhalter einfügen" dieselbe Auswahl. Über '
                + '„Sichtbarkeit" im Menü eines Bausteins erscheint er nur für '
                + 'bestimmte Gruppen, Mitgliedsarten oder Tags. Für andere Mitglieder fällt er weg, und eine Zeile '
                + 'ohne Inhalt verschwindet ganz. Einen anderen Text für die übrigen Mitglieder schreibst du in einen '
                + 'zweiten Baustein mit eigener Sichtbarkeit. Unter „Erziehungsberechtigte" legst du zusätzlich fest, '
                + 'ob ein Baustein nur mit oder nur ohne zweite erziehungsberechtigte Person erscheint, etwa für '
                + '„beide Erziehungsberechtigte".',
            placeholdersText: 'Beim Erstellen füllt Ember jedes Feld mit den Daten des Mitglieds, so wie sie gerade '
                + 'eingetragen sind. Namen sind immer die amtlichen Namen, nur der Rufname ist eine Ausnahme.',
            fontText: 'Einzelne Wörter druckst du in einer anderen Schrift. Markiere sie und wähle im Menü des '
                + 'Editors unter „Schriftart" eine Schrift. Zur Auswahl stehen alle Schriften der Wache, ihres '
                + 'Verbands und der Instanz und die mitgelieferten, jede mit einer Zeile Beispieltext. Im Editor '
                + 'erscheinen die Wörter in ihrer Schrift. Lässt sich eine Schrift dort nicht zeigen, etwa eine der '
                + 'Schriften nur für Briefe, sind die Wörter gepunktet unterstrichen, und zeigst du mit der Maus '
                + 'darauf, steht dort der Name der Schrift. „Schrift der Vorlage" setzt die Wörter zurück. Gibt es '
                + 'eine Schrift später nicht mehr, druckt Ember die Wörter in der Schrift der Vorlage.',
            alignText: 'Absätze und Überschriften richtest du mit den vier Ausrichtungs-Buttons der Werkzeugleiste '
                + 'aus: linksbündig, zentriert, rechtsbündig oder im Blocksatz. So steht etwa ein Titel mittig oder '
                + 'ein Ort mit Datum rechts, im Editor wie im PDF.',
            importText: 'Hast du die Bescheinigung schon als Word- oder OpenDocument-Text, importiere sie. Lücken in '
                + 'eckigen Klammern wie [Vorname Nachname] oder [Geburtsdatum] werden zu Platzhaltern, alles andere '
                + 'bleibt Text. Der Text landet als ein Baustein im Brief, ein Bild auf eigener Zeile als eigener '
                + 'Bildbaustein. Kopf- und Fußzeile richtest du danach selbst ein.',
            datesTitle: 'Datumsformate',
            datesText: 'Wählst du ein Datum aus, etwa Geburtsdatum, Mitglied seit, das heutige Datum oder ein '
                + 'Datumsfeld im Profil, fragt die Auswahl zum Schluss nach dem Format. Jedes Format zeigt ein '
                + 'Beispiel: 03.10.2026, 3. Oktober 2026, 3. Okt. 2026, Oktober 2026, 2026 oder Samstag, '
                + '3. Oktober 2026. Beginn und Ende eines Termins gibt es auch mit Uhrzeit. Im Text steht das '
                + 'Format gleich beim Feld, etwa „Geburtsdatum (3. Oktober 2026)". Ein Datum ohne Format sieht '
                + 'aus wie 03.10.2026.',
            datesOwnText: 'Unter „Eigenes Format" schreibst du das Format selbst, mit den Zeichen aus der Tabelle. '
                + 'Dazwischen dürfen Leerzeichen, Punkt, Komma, Doppelpunkt, Schrägstrich und Bindestrich stehen, '
                + 'höchstens 40 Zeichen. Darunter siehst du gleich, wie es aussieht. Monate und Wochentage stehen '
                + 'in der Sprache der Vorlage.',
            dateTokensSign: 'Zeichen',
            dateTokensMeaning: 'Bedeutung',
            dateTokensExample: 'Beispiel',
            dateTokens: {
                day: 'Tag ohne führende Null',
                dayTwoDigits: 'Tag mit zwei Ziffern',
                weekdayShort: 'Wochentag, kurz',
                weekday: 'Wochentag, ausgeschrieben',
                month: 'Monat als Zahl ohne führende Null',
                monthTwoDigits: 'Monat mit zwei Ziffern',
                monthShort: 'Monat, kurz',
                monthName: 'Monat, ausgeschrieben',
                yearTwoDigits: 'Jahr mit zwei Ziffern',
                year: 'Jahr mit vier Ziffern',
                hour: 'Stunde ohne führende Null, nur bei Terminen',
                hourTwoDigits: 'Stunde mit zwei Ziffern, nur bei Terminen',
                minute: 'Minute mit zwei Ziffern, nur bei Terminen',
            },
            signatureTitle: 'Unterschriften',
            signatureText: 'Eine Unterschriftszeile setzt du im Text als eigenen Baustein. Wähle, wer unterschreibt: '
                + 'die teilnehmende Person, die ausstellende Person, die erste oder zweite erziehungsberechtigte Person, '
                + 'alle Erziehungsberechtigten mit je einer eigenen Linie oder eine beliebige von ihnen. Im Dokument '
                + 'steht eine Linie zum Unterschreiben, und das PDF enthält dort ein leeres Unterschriftsfeld. Direkt '
                + 'unter der Linie druckt Ember immer den Namen der Person, die dort unterschreibt, bei einer '
                + 'beliebigen erziehungsberechtigten Person mit dem Namen des Mitglieds. Ist niemand bekannt, steht '
                + 'dort die Rolle. Darunter folgt ein kurzer Text mit Platzhaltern, etwa die Funktion. Nennt dieser '
                + 'Text den Namen schon, steht er nur einmal da.',
            signatureGuardiansText: 'Hat ein Mitglied nur eine erziehungsberechtigte Person, fällt die Zeile für die '
                + 'zweite weg, und ihre Angaben bleiben leer, ohne als fehlend zu gelten. Fehlt jede '
                + 'erziehungsberechtigte Person, nennt Ember die Angaben der ersten als fehlend.',
            signatureTwiceText: 'Jede Person unterschreibt in einem Dokument höchstens einmal. Zwei Zeilen für '
                + 'dieselbe Person sind nur als Alternativen möglich, deren Sichtbarkeit sich nie überschneidet. '
                + 'Trifft beides doch auf ein Mitglied zu, erstellt Ember das Dokument für dieses Mitglied nicht.',
            signatureStatementText: 'Jede Zeile und jedes Unterschriftsfeld kann eine eigene Erklärung haben, etwa '
                + '„Ich bin einverstanden, dass mein Kind am Zeltlager teilnimmt." Sie steht beim Unterschreiben über '
                + 'der Bestätigung und wird mit unterschrieben. Ohne eigene Erklärung gilt die übliche in der Sprache '
                + 'der Vorlage: Erziehungsberechtigte erklären dabei mit Namen des Mitglieds, dass sie '
                + 'erziehungsberechtigt sind.',
            fillInText: 'Ein Feld zum Ausfüllen (im Brief ein Baustein, im PDF eine Feldart) fragt die unterschreibende '
                + 'Person nach eigenen Angaben, etwa einer Telefonnummer für den Notfall. Du gibst ihm eine Bezeichnung, '
                + 'wählst, wer es ausfüllt, und legst fest, ob es Pflicht ist und wie viele Zeichen es fasst. Die Person '
                + 'füllt es beim Unterschreiben aus, Ember schreibt den Wert vor dem Versiegeln an seine Stelle und nennt '
                + 'ihn im Signaturnachweis. Gilt es für alle Erziehungsberechtigten, füllt jede ihr eigenes aus. Die '
                + 'Vorlage braucht dafür ein Unterschriftsfeld derselben Person. Unterschreibt jemand auf Papier, '
                + 'bleibt das Feld zum Ausfüllen von Hand.',
            signatureRequestText: 'Erstellen allein bittet niemanden um eine Unterschrift. Nach dem Erstellen zeigt '
                + 'Ember, wer welches Feld unterschreiben soll, und fordert die Unterschriften auf Knopfdruck an. '
                + 'Das geht auch später mit einem Klick auf das Dokument in der Liste der erstellten Dokumente.',
            signatureKeepText: 'Unter „Unterschriften" im Reiter Allgemein legst du fest, wie lange unterschriebene '
                + 'Dokumente nach dem Austritt aufbewahrt werden und ob die Kopie per E-Mail das PDF enthält. Eine '
                + 'Anforderung übernimmt diese Einstellungen und die Erklärungen, wenn sie gestellt wird. Spätere '
                + 'Änderungen der Vorlage gelten nur für neue Anforderungen.',
            pdfTitle: 'PDF und Felder',
            pdfText: 'Eine PDF-Vorlage füllt ein hochgeladenes Formular aus. Speichere die Vorlage, lade das PDF hoch '
                + 'und setze Felder auf seine Seiten: ein Textfeld schreibt Text mit Platzhaltern, ein Ankreuzfeld setzt '
                + 'ein Kreuz, wenn sein Wert Ja ist, und ein Unterschriftsfeld bleibt leer zum Unterschreiben.',
            pdfFieldsText: 'Ziehe ein Feld an seine Stelle und an der Ecke auf die richtige Größe. Mit den '
                + 'Pfeiltasten verschiebst du es genauer. Ein Text, der nicht passt, wird kleiner oder bricht in weitere '
                + 'Zeilen um. Mit „Größe beibehalten" bleibt er so groß und läuft über das Feld hinaus weiter. '
                + 'Ein Unterschriftsfeld für alle Erziehungsberechtigten teilt sich beim Erstellen in je ein '
                + 'Feld nebeneinander, eines für die zweite erziehungsberechtigte Person fällt bei nur einer weg.',
            pdfFormText: 'Hat das PDF eigene Formularfelder, stehen sie darunter. Du füllst sie mit Platzhaltern oder '
                + 'lässt sie, wie sie sind. Beim Erstellen werden alle Felder fest in die Seite übernommen.',
            pdfVersionText: 'Kommt eine neue Fassung des Formulars, lade sie einfach hoch. Die Felder bleiben, wo sie '
                + 'waren, und du prüfst sie über den neuen Seiten. Schon erstellte Dokumente bleiben, wie sie sind.',
            questionsTitle: 'Abfragen beim Erstellen',
            questionsText: 'Unter „Abfragen" legst du fest, was beim Erstellen eingetragen wird: ein Text, ein Datum, '
                + 'eine Zahl, ein Eintrag aus einer Auswahl oder ein Kreuz, etwa „Ausgetreten am" oder „In eine andere Gruppe gewechselt". Jede Abfrage steht '
                + 'danach in der Platzhalter-Auswahl unter „Abfragen" und lässt sich im Text, auf PDF-Feldern und in '
                + 'Formularfeldern einsetzen. Ein Datum nimmt dieselben Formate wie jedes andere Datum.',
            questionsSuggestionText: 'Ein Vorschlag füllt die Antwort für das gewählte Mitglied vor, mit festem Text '
                + 'oder Platzhaltern. Beim Erstellen für ein Mitglied stehen die Abfragen unter „Angaben" über der '
                + 'Vorschau und lassen sich ändern. Beim Selbst-Erstellen und beim Erstellen für viele Mitglieder '
                + 'fragt Ember nichts, dann gilt der Vorschlag. Eine Pflichtangabe ohne Antwort gilt als fehlender Wert.',
            questionsCheckText: 'Ein Kreuz erscheint im Brief als angekreuztes oder leeres Kästchen und setzt auf '
                + 'einem PDF das Kreuz eines Ankreuzfelds. Nennt sein Vorschlag ein Ja-Nein-Feld des Profils, ist es '
                + 'bei Ja schon angekreuzt, und beim Erstellen lässt es sich trotzdem setzen oder entfernen. '
                + 'Ankreuzfelder aus der Zeit vor den Abfragen sind dafür schon zu Abfragen geworden.',
            questionsLimitsText: 'Jede Abfrage kann eingrenzen, was als Antwort gilt: ein Datum frühestens oder '
                + 'spätestens an einem festen Tag oder einige Tage ab dem Erstellen, ein Text höchstens so lang oder in '
                + 'einem Format wie Postleitzahl, eine Zahl zwischen zwei Grenzen oder nur ganz. Eine Auswahl bietet '
                + 'genau ihre Einträge an. Eine Antwort außerhalb der Grenzen nimmt Ember nicht an. Liegt ein '
                + 'Vorschlag außerhalb, gilt er als nicht beantwortet.',
            wordFormTitle: 'Word-Formular importieren',
            wordFormText: 'Hast du ein Formular als Word-Datei mit Feldern zum Ausfüllen, wähle in der Liste der '
                + 'Vorlagen „Aus Word-Formular erstellen". Ember macht daraus eine PDF-Vorlage mit demselben Aussehen '
                + 'und setzt ein Feld an jede Stelle, die im Formular ausgefüllt wird. Das gilt für Textfelder, '
                + 'Zahlenfelder, Kontrollkästchen, Datumsfelder und Auswahllisten, alte wie neue. Die Einträge einer '
                + 'Auswahlliste und die Höchstlänge eines Textfelds übernimmt Ember als Grenzen der Abfrage.',
            wordFormFieldsText: 'Steht vor einem Feld eine bekannte Bezeichnung wie Name, Vorname, Geb.-Datum, '
                + 'Eintritt, Datum, Bearbeiter oder der Name eines Profilfelds, füllt Ember es mit den Daten des '
                + 'Mitglieds. Eine Ausweis-, Personal- oder Mitgliedsnummer findet ihr Profilfeld unter jedem dieser '
                + 'Namen. Alle übrigen Felder werden zu Abfragen, jedes Kontrollkästchen zu einem Kreuz. Danach zeigt '
                + 'Ember, was erkannt wurde, und öffnet die Vorlage im Editor, wo du alles anpassen kannst.',
            wordFormFontsText: 'Nutzt das Formular Schriften, die nicht hochgeladen sind, fragt Ember vor dem '
                + 'Umwandeln für jede, in welcher Schrift es stattdessen erscheinen soll. Ersetzt wird nichts ohne '
                + 'deine Wahl. Für Arial, Times New Roman, Courier New, Calibri und Cambria ist eine mitgelieferte '
                + 'Schrift mit denselben Buchstabenbreiten vorgewählt (Liberation, Carlito, Caladea), für Frutiger, '
                + 'Myriad und ähnliche Schriften Open Sans, bei einem leichten Schnitt wie Frutiger 45 Light in '
                + 'ihrem leichten Schnitt. Soll das Formular im Original erscheinen, lade die Schrift unter '
                + 'Dokumente → Schriftarten hoch und importiere es erneut.',
            wordFormPreviewText: 'Unter der Auswahl zeigt eine Vorschau das Formular zweimal: als Original und '
                + 'mit den gewählten Schriften. Beide Seiten tragen dieselben Beispielwerte in die Felder ein, so '
                + 'lässt sich der Text in den Feldern direkt vergleichen. Das Original erscheint in den Schriften, die das Formular '
                + 'enthält. Für jede andere lässt sich die Schriftdatei hinzufügen, auch wenn sie sich anders nennt, '
                + 'etwa Frutiger LT Std für Frutiger 45 Light. Sie gilt nur für die Vorschau und wird nicht '
                + 'gespeichert. Ohne Datei zeigt das Original eine ähnliche Schrift und weist darauf hin. Neben der '
                + 'Schrift wählst du die Stärke, leicht oder normal, wo die Schrift einen leichten Schnitt hat. Fetter '
                + 'Text bleibt fett. Setzt die Ersatzschrift ihre Buchstaben breiter und brechen Zeilen anders um, '
                + 'verkleinere sie in Prozent und aktualisiere die Vorschau. Die Felder der Vorlage drucken in '
                + 'derselben Schrift und Größe wie der Text an ihrer Stelle.',
            pronounsTitle: 'Pronomen und Sprache',
            pronounsText: 'Pronomen folgen dem Geschlechtsfeld der Wache: Jede Antwort dort legt fest, welche Pronomen in '
                + 'Dokumenten stehen, je Sprache, oder dass der Vorname steht. Ohne Antwort steht ebenfalls der '
                + 'Vorname. Die Sprache der Vorlage stellst du unter Allgemein ein.',
            pronounsNameText: 'Pronomen-Platzhalter gibt es als er/sie, ihn/sie, ihm/ihr und sein/ihr, jeweils auch '
                + 'für den Satzanfang. Sein/ihr gibt es zusätzlich mit Endung, etwa seine/ihre oder seinen/ihren. '
                + 'Steht der Vorname, wird beim Besitz „Lenas" geschrieben, ohne Endung.',
            selfServiceTitle: 'Für wen',
            selfServiceText: '„Für wen“ legt fest, für welche Mitglieder die Vorlage erstellt wird, ganz gleich von wem: '
                + 'von der Verwaltung, in Serien, vor Ort, bei Terminen und von den Mitgliedern selbst. So erscheint eine '
                + 'Fotoerlaubnis für Jugendliche gar nicht erst bei Erziehungsberechtigten. Ohne Auswahl gilt sie für alle. '
                + 'Darunter gibst du die Vorlage frei, damit diese Mitglieder sie unter Dokumente → Selbst erstellen '
                + 'finden, und legst fest, wie viele Tage bis zum nächsten Mal vergehen müssen.',
            previewTitle: 'Vorschau',
            previewText: 'Die Vorschau zeigt den Brief so, wie er gedruckt wird. Ohne Mitglied stehen die Namen der '
                + 'Platzhalter darin, mit einem Mitglied seine Daten. Fehlende Angaben werden genannt. Abgelegt '
                + 'wird hier nichts: Dokumente erstellst du unter Dokumente → Ablage oder auf der Seite eines '
                + 'Mitglieds.',
            tip: 'Speichere nach jeder Änderung: Erstellt wird immer aus der gespeicherten Fassung.',
        },
        documents: {
            title: 'Ablage',
            subtitle: 'Die Ablage der Wache und die Dokumente einzelner Mitglieder',
            whatIs: 'Wofür die Ablage da ist',
            whatIsText: 'Hier liegen Dateien, die zu Mitgliedern gehören: Einverständnisse, '
                + 'Nachweise, Verträge. Ein Dokument kann zu mehreren Mitgliedern gehören, und es '
                + 'kann auch ganz ohne Zuordnung in der Ablage liegen.',
            whatIsText2: 'Jedes Mitglied findet seine Dokumente im Profil und unter Dokumente → Meine Dokumente. '
                + 'Unter Dokumente → Ablage siehst du die gesamte Ablage, seitenweise, mit '
                + 'Suche und Filter auf ein Mitglied.',
            rightsTitle: 'Wer was darf',
            rightsRead: 'Die eigenen Dokumente darf jeder lesen, dafür braucht es kein Recht.',
            rightsSelf: 'Zum Hochladen im eigenen Profil braucht es das Recht „Eigene Dokumente hochladen".',
            rightsOthers: 'Für andere hochladen, Dokumente Mitgliedern zuordnen, taggen '
                + 'und löschen darf, wer „Mitgliederdokumente verwalten" hat. „Mitglieder '
                + 'bearbeiten" allein reicht dafür nicht.',
            rightsOwn: 'Die Ablage hat eigene Rechte, und sie trennen die Papiere der Wache von '
                + 'denen der Mitglieder: „Dokumente einsehen" und „Dokumente verwalten" gelten für '
                + 'die Ablage der Wache, „Mitgliederdokumente einsehen" und „Mitgliederdokumente '
                + 'verwalten" für alles, was einer Person zugeordnet ist. „Dokumente" fasst die '
                + 'vier zusammen. So lässt sich etwa dem Gerätewart die Ablage öffnen, ohne ihm '
                + 'die Papiere der Mitglieder zu geben. Ebenso darf jemand Mitglieder einsehen oder '
                + 'bearbeiten, ohne ihre Dokumente zu sehen.',
            rightsBound: 'Das Recht folgt dem einzelnen Dokument, nicht der Ablage: Ein Dokument, '
                + 'das einem Mitglied zugeordnet ist, sieht nur, wer „Mitgliederdokumente '
                + 'einsehen" hat. Ein Dokument ohne Zuordnung ist die Ablage der Wache und braucht '
                + '„Dokumente einsehen". Wer nur eines der beiden Rechte hat, sieht in der Ablage '
                + 'nur den Teil, den es öffnet.',
            moduleTitle: 'Wenn die Wache keine Ablage braucht',
            moduleText: 'Die Ablage ist ein Modul. Unter Verwaltung → Module lässt sie sich '
                + 'abschalten, dann verschwindet die Seite aus der Navigation. Der Datenexport '
                + 'eines Mitglieds enthält seine Dokumente trotzdem: eine abgeschaltete Seite ist '
                + 'kein Grund, jemandem seine eigenen Daten vorzuenthalten.',
            generateTitle: 'Ein Dokument aus einer Vorlage erstellen',
            generateText: 'Mit „Dokument erstellen" in der Leiste oben wählst du eine Vorlage und das Mitglied, '
                + 'für das sie gedacht ist. Die Vorschau zeigt das Dokument und nennt fehlende Angaben. Mit '
                + '„Erstellen" liegt es beim Mitglied, und die Ablage öffnet es gleich.',
            generateRightsText: 'Den Button sieht, wer „Mitgliederdokumente verwalten" hat. Vorlagen für Termine '
                + 'stehen hier nicht zur Wahl, weil ihnen ohne Termin die Angaben fehlen.',
            bulkTitle: 'Für mehrere Mitglieder erstellen',
            bulkText: 'Über „Für mehrere Mitglieder erstellen" in der Leiste oben wählst du eine Vorlage und für wen '
                + 'sie erstellt wird: nach Gruppen, Mitgliedstypen und Tags, oder ohne Auswahl für alle aktuellen '
                + 'Mitglieder. In der Mitgliederliste geht das auch für ausgewählte Mitglieder, über „Exportieren" '
                + 'und „Dokumente erstellen".',
            bulkPreviewText: 'Die Vorschau zeigt das Dokument des ersten Mitglieds und nennt alle Mitglieder, bei '
                + 'denen Angaben fehlen. Du entscheidest, ob für sie trotzdem ein Dokument mit Linien zum Ausfüllen '
                + 'entsteht oder ob sie ausgelassen werden.',
            bulkRunText: 'Die Erstellung läuft im Hintergrund weiter, auch wenn du die Seite verlässt. Unter der '
                + 'Liste der Ablage siehst du den Fortschritt und danach, für wen nichts abgelegt wurde und warum.',
            unboundTitle: 'Die Ablage der Wache finden',
            unboundText: 'Auf der Seite gibt es den Schalter „Nur ohne Mitglied". Er zeigt genau '
                + 'die Dokumente, die zu niemandem gehören, also Verträge, Prüfberichte und was '
                + 'die Wache über sich selbst aufbewahrt. Den Schalter sieht, wer „Dokumente '
                + 'einsehen" hat.',
            rightsHidden: 'Ein verborgenes Dokument sieht nur, wer „Mitgliederdokumente einsehen" '
                + 'hat. Das Mitglied selbst sieht es nicht.',
            previewTitle: 'Vorschau',
            previewText: 'Bilder, Textdateien und PDFs zeigt Ember direkt an. Von Bildern und PDFs '
                + 'entsteht außerdem ein Vorschaubild für die Kachel, bei PDFs aus der ersten '
                + 'Seite. Alles andere lädst du herunter.',
            searchTitle: 'Suchen und sortieren',
            searchText: 'Die Suche geht über den Titel und, wo lesbar, über den Inhalt: bei PDFs '
                + 'und Textdateien wird der Text mit durchsucht.',
            tagsText: 'Tags sind freier Text. Was es noch nicht gibt, entsteht beim '
                + 'Speichern, du musst nichts vorher anlegen.',
            keepTitle: 'Bei Archivierung behalten',
            keepText: 'Wird ein Mitglied als ehemalig markiert, verschwinden seine Dokumente. Was '
                + 'du als „bei Archivierung behalten" gekennzeichnet hast, bleibt. Das ist für '
                + 'rechtlich bindende Dokumente gedacht, die den Austritt überdauern müssen.',
            exportText: 'Fordert jemand seine Daten an, sind die Dokumente enthalten, die über ihn '
                + 'gehalten werden, samt Dateien und einschließlich der verborgenen.',
            deletedText: 'Wird ein Mitglied ganz gelöscht, auch mit seinem Konto, bleibt ein '
                + 'behaltenes Dokument mit seinem Namen stehen, gekennzeichnet als „gelöscht". Es '
                + 'bleibt damit ein Mitgliederdokument und wird nicht zur Ablage der Wache.',
            pruneTitle: 'Aufräumen',
            pruneText: 'Der Schalter „Nur von Ausgeschiedenen" zeigt die Dokumente, deren Personen '
                + 'alle ausgeschieden sind, archiviert oder gelöscht. Ein Dokument, das noch zu '
                + 'jemandem von heute gehört, ist nicht dabei.',
            pruneText2: 'Mit den Kästchen auf den Kacheln wählst du Dokumente aus, mit „Alle '
                + 'auswählen" jedes, das der Filter findet, über alle Seiten. „Ausgewählte '
                + 'löschen" entfernt sie nach einer Rückfrage in einem Zug, auch die zum Behalten '
                + 'markierten. Dafür brauchst du „Mitgliederdokumente verwalten".',
            sealedTitle: 'Versiegelte Dokumente und Unterschriften',
            sealedText: 'Ein unterschriebenes Dokument ist versiegelt. Es lässt sich nicht löschen und bleibt bei '
                + 'den Mitgliedern, für die es versiegelt wurde. Jede neue Unterschrift ergibt eine neue Fassung.',
            sealedStateText: 'Wurde um Unterschriften gebeten, zeigt die Kachel, wie es steht: unterschrieben, '
                + 'teilweise unterschrieben mit der Zahl der Unterschriften, offen, zurückgezogen oder ersetzt. '
                + '„Niemand kann unterschreiben" heißt, dass ein Feld auf jemanden wartet, den es nicht gibt.',
            sealedVersionsText: '„Herunterladen" speichert die aktuelle Fassung. Unter „Versiegelte Fassungen" '
                + 'speicherst du jede frühere Fassung einzeln, über das Symbol neben ihr.',
            sealedRecordText: 'Neben jeder Fassung gibt es den Nachweis: Er zeigt, wer wann und womit unterschrieben hat. '
                + 'Das Dokument selbst zeigt nur die Unterschriften. Der Nachweis wird beim Herunterladen erstellt und von der Wache versiegelt, '
                + 'zum Aufheben und Ausdrucken. „Mit Nachweis" gibt dir eine Kopie aus Dokument und Nachweis zum Weitergeben, aber keine neue Fassung.',
            sealedManageText: 'Wer Mitgliederdokumente verwalten darf, sieht im geöffneten Dokument jedes '
                + 'Unterschriftsfeld. Wie das geht, steht unter Erstellte Dokumente.',
            filingRulesTitle: 'Dokumente aus Postfächern',
            filingRulesText: 'Ember kann Anhänge aus E-Mail-Postfächern in die Ablage legen. Die Regeln dafür '
                + 'gehören zu den Postfächern und stehen unter Verwalten → Post-Import. Wer sie ändern darf, '
                + 'findet unter der Ablage einen Link dorthin.',
            tip: 'Ein Dokument, das mehrere betrifft, lädst du einmal hoch und ordnest es beim '
                + 'Öffnen den weiteren Mitgliedern zu. So bleibt es eine Datei statt drei.',
        },
        financeOverview: {
            title: 'Finanzen',
            subtitle: 'Kontoinhaber, Konten und wer sie nutzt',
            whatIs: 'Was du hier findest',
            whatIsText: 'Im Bereich Finanzen hält die Organisation fest, wo ihr Geld liegt. Das kann das Konto des '
                + 'Fördervereins sein, die Kasse im Büro oder das Konto der Jugendfeuerwehr.',
            holdersText: 'Ein Kontoinhaber ist, wem das Geld gehört: die Organisation selbst, ihr Förderverein oder die '
                + 'Jugendfeuerwehr. Jedes Konto gehört genau einem Kontoinhaber.',
            accountsText: 'Ein Konto ist, wo das Geld liegt: ein Bankkonto, eine Kasse oder ein Verrechnungskonto.',
            ownTitle: 'Für mich',
            ownText: 'Öffnest du den Bereich Finanzen, landest du in der Übersicht. Sie beginnt mit „Für mich“: deine '
                + 'Beiträge, deine Erstattungen, deine Bankverbindung und deine Zuwendungen.',
            organisationTitle: 'Organisation',
            overviewText: 'Führst du bei einem Konto die Bücher oder darfst es einsehen, folgt unter „Organisation“ der Überblick: '
                + 'jedes deiner Konten mit dem Stand von heute und den Einnahmen und Ausgaben im Geschäftsjahr, die '
                + 'offenen Rechnungen mit den nächsten fälligen, die Budgets des laufenden Geschäftsjahres mit Ausgaben, Einnahmen und Stand und die '
                + 'Einnahmen und Ausgaben je Kategorie. Sortierst oder bearbeitest du Erstattungen, stehen dort auch die '
                + 'offenen, getrennt nach denen, die du sortierst, und denen, die auf deine Freigabe oder Auszahlung '
                + 'warten: wie viele, was sie zusammen ausmachen und die fünf ältesten. Liest du '
                + 'ein Konto, auf das Beiträge gezahlt werden, stehen dort auch die offenen Beiträge mit den zuerst '
                + 'fälligen; jeder führt zu seiner Liste.',
            overviewEmptyText: 'Ein Teil erscheint nur, wenn etwas darin steht. Hast du in den Finanzen keine Rolle, '
                + 'siehst du nur „Für mich“.',
            duesText: 'Oben stehen deine Mitgliedsbeiträge: was du zahlst, bis wann und was schon bezahlt ist. Bei '
                + 'einem offenen Beitrag stehen Empfänger, IBAN und Verwendungszweck, und der Zahlcode füllt die '
                + 'Überweisung in deiner Banking-App aus.',
            raiseOwnText: 'Ist erlaubt, dass Mitglieder mehr zahlen, legst du mit dem Stift deinen Beitrag selbst '
                + 'fest. Weniger, als verlangt wird, geht nicht. Gibt es für den Beitrag schon eine Rechnung, bleibt '
                + 'er beim Betrag der Rechnung.',
            ownInvoiceText: 'Gibt es für einen Beitrag eine Rechnung, lädst du sie neben dem Betrag als PDF herunter.',
            wardsDuesText: 'Betreust du Kinder oder andere Mitglieder, stehen ihre Beiträge mit ihrem Namen bei deinen. '
                + 'Du bezahlst sie mit dem Zahlcode und legst ihren Beitrag fest, wo das erlaubt ist.',
            reimbursementText: 'Hast du Geld für die Organisation ausgelegt, beantragst du unter Erstattungen die Erstattung mit dem Beleg. '
                + 'Gib an, wofür und wie viel. Von welchem Konto bezahlt wird, legt fest, wer Erstattungen sortiert. Dafür '
                + 'brauchst du das Recht „Erstattungen beantragen“; was du schon beantragt hast, siehst du auch ohne es.',
            reimbursementStepsText: 'Bis die Erstattung freigegeben ist, kannst du sie ändern oder zurückziehen. Der '
                + 'Kassenwart des zugeordneten Kontos gibt sie frei und zahlt sie aus. Du bekommst jedes Mal eine Benachrichtigung. Wird sie '
                + 'abgelehnt, steht der Grund dabei.',
            bankText: 'Hast du für die Organisation Geld ausgelegt, bekommst du es auf das Konto zurück, das du hier einträgst. '
                + 'Nur wer bei einem Konto dieser Organisation die Bücher führt, sieht es, und nur, um dir Geld zu überweisen.',
            bankChangeText: 'Mit „Bearbeiten“ änderst du die Bankverbindung, mit „Entfernen“ löschst du sie. Vorher '
                + 'erscheint eine Rückfrage.',
            donationsTitle: 'Zuwendungen',
            donationsText: 'Hast du gespendet, erscheint der Kasten Zuwendungen. Je Kontoinhaber und Jahr steht dort, '
                + 'wie viel du gegeben hast. Ein blaues Abzeichen zeigt, wie viel davon noch keine Bestätigung hat. '
                + 'Ein grünes Abzeichen zeigt, dass alles bestätigt ist.',
            donationsIssueText: 'Mit „Bestätigung erstellen“ bekommst du sofort eine Zuwendungsbestätigung für alles, was '
                + 'noch offen ist. Darüber erscheint ein Knopf, mit dem du sie gleich speicherst. Die Bestätigung gibst du '
                + 'dem Finanzamt. Spendest du im selben Jahr später noch einmal, erstellst du dafür eine weitere.',
            donationsReceiptsText: 'Jede Bestätigung steht mit Nummer, Betrag und Datum bei ihrem Jahr. Mit dem Pfeil '
                + 'speicherst du sie als PDF.',
            donationsWardsText: 'Betreust du Kinder, steht unter deiner eigenen Zeile jedes Kind mit Namen und Betrag. '
                + 'Eine Bestätigung umfasst deine Zuwendungen und die der Kinder. Darauf stehst du als Zuwendender, weil du '
                + 'das Geld gegeben hast. In der Anlage steht bei den Zeilen eines Kindes, für wen sie waren.',
            donationsBlockedText: 'Fehlt deine Anschrift, steht beim Jahr, welche Felder du in deinem Profil ausfüllen '
                + 'musst. Der Link führt direkt dorthin. Sind die Bestätigungen noch nicht fertig eingerichtet, steht das '
                + 'ebenfalls dabei. Dann hilft dir, wer die Finanzen einrichtet.',
            accessTitle: 'Wer ein Konto sieht',
            accessText: 'Bei jedem Konto ist eingetragen, wer die Bücher führt und wer es nur einsehen darf. Nur '
                + 'diese Personen sehen das Konto. Ist niemand eingetragen, sieht es niemand.',
            managerText: 'Wer die Finanzen einrichtet, legt Kontoinhaber und Konten an. Ein Konto sieht diese Person '
                + 'trotzdem nur, wenn sie sich selbst dort einträgt.',
            pagesTitle: 'Die Seiten im Bereich Finanzen',
            pageOwn: 'Zuerst deine Beiträge, deine Erstattungen, deine Bankverbindung und deine Spenden mit ihren '
                + 'Bestätigungen, darunter der Überblick über die Konten, Rechnungen und Budgets, die du einsiehst.',
            pageReimbursements: 'Erstattungen der Mitglieder freigeben, auszahlen oder ablehnen. Nur für Kassenwarte.',
            pageDues: 'Mitgliedsbeiträge planen, Zahlungen buchen und sehen, wer noch fehlt. Für alle, die ein Konto lesen, auf das Beiträge gezahlt werden.',
            pageDocuments: 'Zuwendungsbestätigungen ausstellen und per E-Mail verschicken. Für Kassenwarte.',
            pageAccounts: 'Die Konten, deren Bücher du führst oder die du einsehen darfst.',
            pageAddressBook: 'An wen die Organisation zahlt, mit Bankverbindung und Zahlcode. Nur für Kassenwarte.',
            pageInvoices: 'Erhaltene und gestellte Rechnungen, vom Eingang bis zur Zahlung. Hier stellen Kassenwarte auch Rechnungen aus.',
            pageBudgets: 'Was die Organisation in einem Geschäftsjahr ausgeben will und einzunehmen erwartet, soweit sie es dir zeigt. Hier plant auch die Finanzverwaltung die Budgets.',
            pageSetup: 'Kontoinhaber, Konten und Kategorien anlegen, festlegen, wer welches Konto nutzt, wann das '
                + 'Geschäftsjahr beginnt und wer die Budgets sieht. Solange dort noch etwas fehlt, zeigt die Übersicht '
                + 'oben eine Liste der offenen Schritte.',
            searchTitle: 'Schnellsuche',
            searchText: 'Die Schnellsuche (Strg + K) findet ab zwei Zeichen Rechnungen nach ihrer Nummer, Rechnungen und '
                + 'Beiträge nach ihrer Zahlungsreferenz, Buchungen nach ihrer Nummer wie 2026-0007 oder nur 0007 und '
                + 'Zuwendungsbestätigungen nach ihrer Nummer. Sie findet nur, was auf Konten und Töpfen liegt, die du '
                + 'einsiehst; Belege von Erstattungen nur, wenn du sie sortierst oder bearbeitest. Ein Treffer öffnet die '
                + 'Rechnung, den Beitrag, das Konto an der Buchung oder die Bestätigungen. Siehst du nur einen Topf ein, '
                + 'öffnet sich das Konto bei diesem Topf.',
            tip: 'Du siehst nur die Seiten, auf denen es für dich etwas gibt. Die Einrichtung siehst du nur mit dem '
                + 'Recht, die Finanzen einzurichten. Die Konten siehst du, sobald du bei einem Konto eingetragen bist. '
                + 'Den Haushaltsplan siehst du, sobald du ein Budget verantwortest oder ein Konto einsiehst, oder mit dem '
                + 'Recht „Haushaltsplan einsehen“, wenn die Organisation ihn für Mitglieder öffnet.',
        },
        financeAccounts: {
            title: 'Konten',
            subtitle: 'Die Konten, die du nutzt',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier stehen alle Konten, bei denen du eingetragen bist. Andere Konten der Organisation siehst du '
                + 'hier nicht.',
            accessText: 'Rechts steht, ob du die Bücher eines Kontos führst oder es nur einsehen darfst. Wer die '
                + 'Bücher führt, bucht später auf dem Konto. Wer es einsehen darf, schaut nur zu.',
            howTo: 'So liest du die Liste',
            columnsText: 'Jede Zeile ist ein Konto mit seinem Namen und seiner Art. Bei einem Bankkonto steht die '
                + 'IBAN dabei, in Blöcken zu vier Zeichen. Ein archiviertes Konto trägt ein graues Abzeichen.',
            openText: 'Klicke auf den Namen eines Kontos, um es zu öffnen. Dort siehst du den Kontostand und alle '
                + 'Buchungen eines Geschäftsjahres.',
            filterText: 'Klicke auf eine Spaltenüberschrift, um danach zu sortieren oder zu filtern. Über die '
                + 'Spaltenauswahl oben rechts blendest du Spalten ein und aus.',
            exampleTitle: 'So sieht die Liste aus',
            emptyTitle: 'Wenn die Liste leer ist',
            emptyText: 'Bist du bei keinem Konto eingetragen, bleibt die Liste leer. Frag dann die Person, die die '
                + 'Finanzen einrichtet, ob sie dich bei einem Konto einträgt.',
            managerLabel: 'Nur für alle, die die Finanzen einrichten',
            managerTitle: 'Leere Liste trotz Einrichtungsrecht',
            managerText: 'Auch wer die Finanzen einrichtet, sieht ein Konto erst, wenn er dort eingetragen ist. Die '
                + 'leere Liste zeigt dir dann einen Knopf, der zur Einrichtung führt.',
            tip: 'Ein Konto, das nicht mehr gebraucht wird, wird archiviert statt gelöscht. So bleibt alles '
                + 'erhalten, was darauf festgehalten ist.',
        },
        financeSetup: {
            title: 'Finanzen einrichten',
            subtitle: 'Kontoinhaber, Konten, Kategorien und der Haushaltsplan',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier legst du an, wem das Geld gehört, wo es liegt und wofür es geplant ist. Die Seite hat '
                + 'fünf Reiter: Konten, Kontoinhaber, Kategorien, Haushaltsplan und Partnerorganisationen.',
            noMoneyText: 'Beträge und Buchungen siehst du hier nicht. Dafür musst du bei einem Konto eingetragen sein.',
            checklistTitle: 'Was noch fehlt',
            checklistText: 'Oben zeigt eine Liste, was noch fehlt: ein Kontoinhaber mit Anschrift und Freistellungsbescheid, ein Konto, ein Kassenwart bei jedem Konto und jemand, der Erstattungen beantragen darf. Ein Haken zeigt einen erledigten Schritt. Ein Klick auf einen Schritt führt dorthin, wo du ihn erledigst. Wer Erstattungen beantragen darf, legst du unter Mitglieder → Typberechtigungen fest. Ein Konto, das eine Partnerorganisation teilt, zählt als Kontoinhaber und Konto; ist es nur zum Einsehen geteilt, sitzt der Kassenwart bei der Partnerorganisation.',
            checklistOverviewText: 'Bis alles erledigt ist, steht dieselbe Liste auch in der Finanzübersicht und auf deiner Startseite.',
            holdersTitle: 'Kontoinhaber',
            holdersText: 'Lege zuerst die Kontoinhaber an, zum Beispiel den Förderverein und die Jugendfeuerwehr. '
                + 'Klicke dazu im Reiter Kontoinhaber auf „Kontoinhaber anlegen“. Nur der Name muss ausgefüllt sein.',
            holderReportText: 'Siehst du alle Konten und Töpfe eines Kontoinhabers ein, bietet seine Karte seinen '
                + 'Jahresbericht für das laufende und das letzte Geschäftsjahr an.',
            taxText: 'Die steuerlichen Angaben brauchst du erst für Spendenquittungen und Rechnungen. Ist das '
                + 'Datum des Bescheids eingetragen, trägt der Kontoinhaber ein grünes Abzeichen. Unter „Finanzamt“ '
                + 'trägst du nur den Ort ein, zum Beispiel „Musterstadt“: Zuwendungsbestätigungen drucken davor schon '
                + '„Finanzamt“.',
            vatText: 'Unter „Umsatzsteuer“ wählst du, ob der Kontoinhaber umsatzsteuerpflichtig ist. Neu angelegt ist '
                + 'er es nicht, wie die meisten Vereine als Kleinunternehmer oder befreit. Dann weisen seine Rechnungen '
                + 'keine Umsatzsteuer aus, denn ausgewiesene Steuer wäre geschuldet, und tragen stattdessen seinen '
                + 'Hinweis zur Umsatzsteuer, der vor der ersten Rechnung eingetragen sein muss. Ein '
                + 'umsatzsteuerpflichtiger Kontoinhaber trägt ein gelbes Abzeichen und berechnet je Position 0, 7 oder '
                + '19 %.',
            exemptionKindText: 'Unter „Art des Bescheids“ wählst du, worauf die Steuerbegünstigung beruht: einen '
                + 'Freistellungsbescheid, eine Anlage zum Körperschaftsteuerbescheid oder, bei einem neu gegründeten '
                + 'Verein, einen Feststellungsbescheid nach § 60a AO. Die Startvorlage druckt dazu den passenden Satz '
                + 'des amtlichen Musters.',
            exemptionText: 'Bei den ersten beiden trägst du unter „Veranlagungszeitraum von / bis“ den letzten '
                + 'Veranlagungszeitraum aus dem Bescheid ein, zum Beispiel 2022 bis 2024. Für ein einzelnes Jahr steht in '
                + 'beiden Feldern dasselbe. Ein Feststellungsbescheid nennt keinen Veranlagungszeitraum, deshalb fehlen dort die Felder.',
            exemptionAgeText: 'Ein Freistellungsbescheid und eine Anlage zum Körperschaftsteuerbescheid tragen '
                + 'Zuwendungsbestätigungen fünf Jahre lang, ein Feststellungsbescheid drei. Ein halbes Jahr vorher zeigt '
                + 'der Kontoinhaber ein gelbes Abzeichen „Bescheid läuft bald ab“, danach ein rotes „Bescheid zu alt“. '
                + 'Dann stellt er keine Bestätigungen mehr aus, bis du das Datum eines neueren Bescheids einträgst.',
            removeHolderText: 'Mit dem Stift änderst du einen Kontoinhaber, mit dem Papierkorb entfernst du ihn. '
                + 'Solange ihm noch Konten gehören, lässt er sich nicht entfernen.',
            receiptTemplateText: 'Rechnungen und Zuwendungsbestätigungen kommen aus der einen Vorlage ihrer Art, die in '
                + 'Gebrauch ist. Trägst du bei einem Kontoinhaber das Datum des Bescheids ein und gibt es noch '
                + 'keine Vorlage für Sammelbestätigungen, legt Ember die Startvorlage „Sammelbestätigung über '
                + 'Geldzuwendungen“ an. Jeder Kontoinhaber füllt sie mit seinen eigenen Angaben. Du passt sie unter den '
                + 'Dokumentvorlagen an.',
            accountsTitle: 'Konten',
            accountsText: 'Im Reiter Konten legst du mit „Konto anlegen“ ein Konto an. Wähle den Kontoinhaber, gib '
                + 'dem Konto einen Namen und wähle seine Art.',
            kindsText: 'Es gibt drei Arten: Bankkonto, Kasse und Verrechnungskonto. Nur bei einem Bankkonto trägst '
                + 'du IBAN, BIC und Bank ein. Die IBAN wird beim Speichern geprüft.',
            audienceTitle: 'Wer die Bücher führt und wer einsehen darf',
            audienceText: 'Unter „Führen die Bücher“ wählst du, wer auf dem Konto bucht. Unter „Dürfen einsehen“ '
                + 'wählst du, wer nur zuschauen darf, zum Beispiel die Kassenprüfer. Du kannst Gruppen, Tags, '
                + 'Mitgliedstypen und einzelne Mitglieder wählen.',
            nobodyText: 'Ist bei einem Konto niemand eingetragen, sieht es niemand, auch du nicht. Der Dialog '
                + 'weist dann rot darauf hin, und in der Liste trägt das Konto ein rotes Abzeichen.',
            fundsTitle: 'Töpfe eines Kontos',
            fundsText: 'Jedes Konto hat mindestens einen Topf. Der erste entsteht mit dem Konto, trägt seinen Namen und '
                + 'gehört seinem Inhaber. Teilen sich zwei Inhaber ein Konto, etwa Förderverein und Jugendfeuerwehr, fügst '
                + 'du über das Topf-Symbol in der Kontenliste einen weiteren Topf hinzu. Er bekommt einen Inhaber und einen '
                + 'Anteil am Anfangsbestand, der aus dem ersten Topf kommt: Der erste Topf behält, was übrig bleibt, und der '
                + 'Anfangsbestand des Kontos bleibt gleich. Mehr, als der erste Topf hat, lässt sich nicht abgeben. Solange ein '
                + 'Konto nur einen Topf hat, erscheinen auf den übrigen Seiten keine Töpfe.',
            fundsPeopleText: 'Je Topf trägst du Personen ein, die nur diesen Topf führen oder sehen. Sie sehen Stand und '
                + 'Buchungen, Beiträge, Rechnungen und Budgets ihres Topfs, nie den Rest des Kontos. Kontoauszüge liest '
                + 'nur ein, wer das ganze Konto führt. Wer das ganze Konto führt oder sieht, sieht alle Töpfe. Den '
                + 'ersten Topf kannst du weder archivieren noch löschen, einen anderen Topf nur löschen, solange keine '
                + 'Buchung darin liegt.',
            archiveTitle: 'Archivieren und löschen',
            archiveText: 'Ein Konto, das nicht mehr genutzt wird, archivierst du mit dem Kistensymbol. Mit demselben '
                + 'Knopf nimmst du es wieder in Verwendung.',
            deleteText: 'Mit dem Papierkorb löschst du ein Konto endgültig, mit allem, was darauf festgehalten ist. '
                + 'Vorher erscheint eine Rückfrage.',
            tip: 'Willst du ein Konto selbst sehen, trage dich bei ihm ein. Das Recht, die Finanzen einzurichten, '
                + 'reicht dafür nicht.',
            categoriesTitle: 'Kategorien',
            categoriesText: 'Kategorien ordnen, wofür Geld kommt und geht, zum Beispiel Mitgliedsbeiträge oder '
                + 'Ausrüstung. Eine Kategorie kann unter einer anderen stehen, aber nur eine Ebene tief.',
            directionText: 'Jede Kategorie hat eine Richtung: Einnahmen, Ausgaben oder beides. Das farbige '
                + 'Abzeichen zeigt sie an. Ein Sommerfest bringt zum Beispiel Geld und kostet Geld.',
            donationText: 'Bei einer Kategorie für Einnahmen schaltest du „Zuwendungsbestätigungen“ ein, wenn für ihre '
                + 'Buchungen Bestätigungen ausgestellt werden, etwa für Spenden oder Mitgliedsbeiträge.',
            receiptKindText: 'Unter „Bestätigt als“ legst du fest, ob die Bestätigung eine Geldzuwendung oder einen '
                + 'Mitgliedsbeitrag bestätigt. Beiträge an einen gemeinnützigen Verein stellst du so als Mitgliedsbeitrag '
                + 'aus. In der Vorlage setzt der Platzhalter „Art der Zuwendung“ den passenden Begriff ein.',
            categoryArchiveText: 'Eine Kategorie, die du nicht mehr brauchst, archivierst du mit dem Kistensymbol. '
                + 'Mit dem Papierkorb löschst du sie mit ihren geplanten Beträgen. Stehen noch andere darunter, '
                + 'geht das nicht.',
            settingsTitle: 'Einstellungen',
            yearStartText: 'Im Reiter Haushalt legst du fest, in welchem Monat euer Geschäftsjahr beginnt. Sobald '
                + 'gebucht ist, bleibt der Monat, wie er ist.',
            visibilityText: 'Daneben wählst du, wer die Budgets sieht: nur wer ein Konto einsieht, Mitglieder mit dem Recht '
                + '„Haushaltsplan einsehen“ oder die Öffentlichkeit. Öffentlich zeigst du sie mit dem Baustein „Budgets“, den du im Seiteneditor '
                + 'einer öffentlichen Seite hinzufügst.',
            addressFieldsText: 'Darunter wählst du die Profilfelder, aus denen die Anschrift auf den Zuwendungsbestätigungen '
                + 'kommt, die Mitglieder selbst erstellen. Jedes Feld wird eine Zeile, zum Beispiel Straße und Ort. Mit den '
                + 'Pfeilen änderst du die Reihenfolge, mit dem Kreuz nimmst du ein Feld wieder heraus. Zur Wahl stehen nur '
                + 'Textfelder, die die Mitglieder selbst ausfüllen. Ein gewähltes Feld, das es so nicht mehr gibt, trägt ein '
                + 'rotes Abzeichen; nimm es heraus. Ist kein Feld gewählt, können Mitglieder keine Bestätigung selbst erstellen.',
            budgetPlanText: 'Die Budgets selbst legst du im Haushaltsplan an, für jedes Geschäftsjahr. Im Reiter Haushalt '
                + 'stehen nur der Beginn des Geschäftsjahres, wer die Budgets sieht und die Felder der Anschrift.',
            openText: 'Mit „Für alle Mitglieder einsehbar“ dürfen alle Mitglieder der Organisation das Konto einsehen. '
                + 'Buchen dürfen sie nicht, und öffentlich wird das Konto dadurch nie.',
            shareTitle: 'Konten mit Partnerorganisationen teilen',
            shareText: 'Mit dem Teilen-Symbol in der Kontenliste teilst du ein Konto mit einer Partnerorganisation. Angeboten werden '
                + 'nur Partnerorganisationen, bei denen unter Verwalten das Teilen der Finanzen eingeschaltet ist. Neue '
                + 'Partnerschaften teilen keine Finanzen, bis das jemand einschaltet.',
            shareLevelText: 'Mit „Einsehen“ liest die Partnerorganisation das Konto nur. Mit „Bücher führen“ bucht sie darauf, '
                + 'lädt Rechnungen hoch und bezahlt sie. Teilst du das ganze Konto, sieht sie dafür auch euer Adressbuch, '
                + 'die Namen eurer Mitglieder und deren Bankverbindungen. Bei einem einzelnen Topf bekommt sie nichts '
                + 'davon: Sie trägt Zahlungsempfänger als Namen ein und ruft für die Rechnungen des Topfs den Zahlcode '
                + 'ab, was hier im Verlauf festgehalten wird. Der Dialog weist darauf hin, bevor du teilst.',
            shareWhoText: 'Wer bei der Partnerorganisation das Konto einsieht oder die Bücher führt, legt die Partnerorganisation selbst '
                + 'fest. Jede Änderung von dort steht auf der Kontoseite unter „Änderungen“, mit Organisation und Person, '
                + 'neben den Änderungen eurer eigenen Leute.',
            shareFundText: 'Hat ein Konto mehrere Töpfe, teilst du auch einen einzelnen Topf: mit dem Teilen-Symbol '
                + 'beim Topf im Topf-Dialog. Die Partnerorganisation sieht dann nur diesen Topf, unter dem Namen von Konto und Topf, '
                + 'und bucht nur darauf. Kontoauszüge, Anfangsbestand, Jahresabschluss und die ausgestellten Dokumente '
                + 'bleiben beim ganzen Konto.',
            giveText: 'Ein Budget gibst du im Haushaltsplan im Budget-Dialog unter „An Partnerorganisationen geben“ weiter. Wer dort '
                + 'verantwortlich ist, spaltet Teile davon ab. Ein Budget der ganzen Organisation sieht eine Partnerorganisation nur, '
                + 'wenn du es ihr gibst.',
            partnersTitle: 'Was Partnerorganisationen mit euch teilen',
            partnersText: 'Im Reiter Partnerorganisationen stehen die Konten, die Partnerorganisationen mit euch teilen, und die Budgets, '
                + 'die sie euch geben. Wähle bei jedem Konto, wer es einsieht und, wenn es zum Bücherführen geteilt ist, '
                + 'wer die Bücher führt. Bei jedem Budget wählst du die Verantwortlichen. Ist niemand gewählt, '
                + 'erreicht es niemand.',
        },
        financeAddressBook: {
            title: 'Adressbuch',
            subtitle: 'An wen die Organisation zahlt und von wem sie Geld bekommt',
            whatIs: 'Was ist das?',
            whatIsText: 'Im Adressbuch stehen Firmen und Personen, mit denen die Organisation Geld austauscht, zum Beispiel '
                + 'der Ausrüster oder die Gemeinde. Zu jedem Eintrag gehören Name, Bankverbindung, Anschrift und E-Mail.',
            whoText: 'Das Adressbuch sehen nur die Personen, die bei einem Konto oder Topf die Bücher führen. Alle '
                + 'anderen sehen einen Hinweis darauf. Ändern dürfen es nur die Kassenwarte eines ganzen Kontos. Wer '
                + 'nur die Bücher eines Topfs führt, sieht die Namen und öffnet mit dem Auge Bankverbindung, Anschrift '
                + 'und Zahlcode der Zahlungsempfänger seines Topfs, also derer, die bei einer Buchung, Rechnung oder '
                + 'einem Beitrag des Topfs stehen. Jedes solche Öffnen wird im Verlauf festgehalten, den die '
                + 'Kassenwarte ganzer Konten sehen.',
            howTo: 'So benutzt du es',
            createText: 'Mit „Eintrag anlegen“ fügst du jemanden hinzu. Nur der Name muss ausgefüllt sein. Die IBAN '
                + 'darfst du mit Leerzeichen eingeben, sie wird beim Speichern geprüft.',
            actionsText: 'Rechts an jedem Eintrag zeigst du den Zahlcode; im Menü mit den drei Punkten bearbeitest, archivierst oder löschst du ihn. '
                + 'Ein archivierter Eintrag rückt nach unten und trägt ein graues Abzeichen. Die Liste hat zwei Reiter: '
                + 'Einträge und Mitglieder. Ein Klick auf einen Namen öffnet die Seite des Eintrags oder die Finanzen des Mitglieds.',
            membersTitle: 'Bankverbindungen der Mitglieder',
            membersText: 'Im Reiter Mitglieder stehen alle Mitglieder der Organisation mit ihrer Bankverbindung. Die meisten '
                + 'tragen sie selbst in der Übersicht der Finanzen ein. Für Mitglieder ohne Zugang zu Ember trägst du sie hier '
                + 'mit dem Stift ein, änderst oder entfernst sie. Das Mitglied, sein Haushalt und die anderen '
                + 'Kassenwarte ganzer Konten bekommen dann eine Benachrichtigung mit der gekürzten neuen IBAN.',
            membersFormerText: 'Die Bankverbindung eines ehemaligen Mitglieds wird gelöscht, sobald bei ihm nichts mehr offen ist: '
                + 'kein offener Posten und keine laufende Erstattung. Das geschieht einmal am Tag, ohne Benachrichtigung.',
            membersCodeText: 'Hat ein Mitglied eine Bankverbindung, zeigst du auch für es einen Zahlcode, zum Beispiel '
                + 'um eine Erstattung auszuzahlen.',
            codeTitle: 'Zahlcode',
            codeText: 'Ein Zahlcode ist ein Bild, das deine Banking-App scannt. Sie füllt dann Empfänger, IBAN, Betrag '
                + 'und Verwendungszweck der Überweisung aus. Betrag und Zweck kannst du vorher angeben.',
            codeSafeText: 'Durch das Scannen wird nichts bezahlt. Du prüfst die Überweisung in der App und schickst sie '
                + 'dort ab. Ohne IBAN gibt es keinen Zahlcode.',
            tip: 'Ein Eintrag, den du nicht mehr brauchst, wird besser archiviert als gelöscht. So findest du ihn '
                + 'später noch.',
        },
        financeCounterparty: {
            title: 'Adressbucheintrag',
            subtitle: 'Ein Eintrag des Adressbuchs mit allem, was mit ihm gebucht und offen ist',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Ein Klick auf einen Namen im Adressbuch oder bei einem offenen Posten führt hierher. Die Seite zeigt, '
                + 'ob eine Bankverbindung hinterlegt ist, die offenen und bezahlten Posten, die ausgestellten Belege und die '
                + 'letzten Buchungen mit diesem Eintrag.',
            detailsTitle: 'Bankverbindung und Anschrift',
            detailsText: 'Mit „Bankverbindung zeigen“ öffnest du IBAN, BIC, Anschrift, E-Mail und Notiz, auch bei einem Eintrag ohne IBAN. Wer nur die Bücher eines '
                + 'Topfs führt, sieht den Knopf nur bei den Zahlungsempfängern seines Topfs, und jedes Öffnen wird festgehalten. '
                + 'Während die Organisation umzieht, öffnet sich die Bankverbindung nicht, der Rest der Seite schon.',
            bookingsTitle: 'Was du siehst',
            bookingsText: 'Posten und Buchungen stehen nur, soweit sie auf Konten und Töpfen liegen, die du siehst. Belege '
                + 'erscheinen, wenn du die Bücher aller ihrer Konten und Töpfe führst. Jede Zeile führt zur Rechnung, zum Beitrag oder '
                + 'zur Buchung im Konto.',
        },
        financeMember: {
            title: 'Finanzen eines Mitglieds',
            subtitle: 'Was mit einem Mitglied offen, bezahlt, erstattet und gebucht ist',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Die Seite zeigt die Finanzen eines Mitglieds, wie du sie siehst. Sie ist für alle, die bei einem Konto '
                + 'oder Topf die Bücher führen oder die Erstattungen sortieren.',
            whereText: 'Du erreichst sie über den Namen bei einem offenen Posten, bei den Bankverbindungen der Mitglieder und '
                + 'bei den Erstattungen. Darfst du Mitglieder sehen, steht dasselbe auch im Tab Finanzen auf der Seite des Mitglieds. '
                + 'Das Mitglied selbst sieht seine Finanzen unter „Für mich“ in der Übersicht.',
            sectionsTitle: 'Die Abschnitte',
            sectionsText: 'Oben steht, ob eine Bankverbindung hinterlegt ist. Darauf folgen die Posten mit der Zahl der offenen und '
                + 'dem, was noch fehlt, die Erstattungen, die du sortierst oder bearbeitest, die ausgestellten Rechnungen und '
                + 'Zuwendungsbestätigungen und die letzten Buchungen.',
            reachText: 'Jeder Abschnitt zeigt nur, was auf Konten und Töpfen liegt, die du siehst. Ein Abschnitt ohne Inhalt fehlt.',
            bankTitle: 'Bankverbindung',
            bankText: 'Ob eine Bankverbindung hinterlegt ist, siehst du immer. Die IBAN öffnest du mit „Bankverbindung zeigen“. '
                + 'Führst du nur die Bücher eines Topfs, geht das nur bei Mitgliedern, die bei deinem Topf etwas offen oder bezahlt '
                + 'haben, und jedes Öffnen wird festgehalten.',
            tip: 'Ein Klick auf einen Posten öffnet seinen Beitrag oder seine Rechnung, dort bezahlst du ihn.',
        },
        financePartnerAccount: {
            title: 'Geteiltes Konto',
            subtitle: 'Ein Konto, das eine Partnerorganisation mit euch teilt',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Dieses Konto gehört einer Partnerorganisation. Sie hat es mit eurer Organisation geteilt, und eure Organisation hat '
                + 'dich als Leser oder als Buchführer eingetragen. Die Seite sieht aus wie die eines eigenen Kontos.',
            sameText: 'Buchungen, Kontostand zu Beginn, offene Rechnungen und das Bezahlen funktionieren wie bei einem '
                + 'eigenen Konto. Kategorien, Adressbuch und Mitglieder sind die der Partnerorganisation. Hat das ganze Konto '
                + 'mehrere Töpfe, wählst du beim Buchen den Topf; ist nur ein Topf geteilt, bucht alles auf diesen Topf.',
            differentTitle: 'Was anders ist',
            transferText: 'Umbuchungen gibt es hier nicht, weil Geld nur zwischen Konten derselben Organisation umgebucht wird.',
            recordText: 'Was du änderst, hält die Partnerorganisation mit deinem Namen und eurer Organisation fest.',
            readOnlyText: 'Ist das Konto nur zum Einsehen geteilt, bucht niemand von euch darauf.',
            booksTitle: 'Beiträge, Kontoauszüge und Jahresabschluss',
            duesText: 'Wer die Bücher führt, sieht die offenen Beiträge, die auf dieses Konto gezahlt werden, bucht '
                + 'Zahlungen und nimmt sie zurück. Mitgliedsbeiträge und Sammlungen legt die Partnerorganisation an.',
            statementText: 'Kontoauszüge liest du mit „Kontoauszug einlesen“ ein, wie bei einem eigenen Konto. Die Datei '
                + 'darf höchstens 10 MB groß sein, weil sie zur Partnerorganisation geht.',
            yearText: 'Den Stand des Geschäftsjahres und den Jahresbericht sieht jeder, der das Konto einsehen darf. Die '
                + 'Belege ausgezahlter Erstattungen und die ausgestellten Dokumente liegen nur im ZIP derer, die die '
                + 'Bücher führen. Abschließen und wieder öffnen kann ein Jahr nur die Partnerorganisation.',
            archiveLimitText: 'Ist das ZIP eines Jahres größer als 10 MB, kommt es nicht über die Partnerorganisation hierher. Den '
                + 'Jahresbericht als PDF gibt es trotzdem; das ZIP bekommt, wer bei der Partnerorganisation die Bücher führt.',
            documentsText: 'Rechnungen und Zuwendungsbestätigungen, die die Partnerorganisation auf dieses Konto ausgestellt hat, '
                + 'lädt herunter, wer die Bücher führt. Wer das Konto nur einsieht, sieht eine ausgestellte Rechnung nur als '
                + 'Zeile, ohne Datei und Anschrift. Ausstellen kann nur die Partnerorganisation.',
            receiptText: 'Ein Beleg einer Erstattung, für den noch kein Konto gewählt ist, bleibt im Eingang der '
                + 'Partnerorganisation und erscheint hier erst, wenn er diesem Konto zugeordnet ist.',
            tip: 'Antwortet die Partnerorganisation gerade nicht, fehlt das Konto in der Liste, bis sie wieder erreichbar ist.',
        },
        financePartnerStatement: {
            title: 'Kontoauszug eines geteilten Kontos',
            subtitle: 'Die Zeilen eines Kontoauszugs für ein Konto einer Partnerorganisation prüfen',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Der Kontoauszug liegt bei der Partnerorganisation, die das Konto führt. Du prüfst seine Zeilen wie bei '
                + 'einem eigenen Konto: Rechnung oder Beitrag bezahlen, einer Buchung zuordnen, neu buchen oder auslassen.',
            matchText: 'Vorgeschlagen werden die offenen Rechnungen und Beiträge dieses Kontos, mit Kategorien, Adressbuch '
                + 'und Mitgliedern der Partnerorganisation.',
            recordText: 'Die Partnerorganisation hält das Einlesen und jedes Bestätigen mit deinem Namen und eurer Organisation fest.',
            tip: 'Ist eine Zeile schon bestätigt, bleibt der Kontoauszug bei der Partnerorganisation erhalten.',
        },
        financePartnerInvoice: {
            title: 'Rechnung auf einem geteilten Konto',
            subtitle: 'Eine Rechnung auf einem Konto, das eine Partnerorganisation mit euch teilt',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Die Rechnung liegt bei der Partnerorganisation, auf dem Konto, das sie mit euch teilt. Datei, Angaben '
                + 'und Zahlung siehst du wie bei einer eigenen Rechnung.',
            handleText: 'Führst du die Bücher des Kontos, ergänzt, gibst frei, bezahlst und stornierst du sie hier. '
                + 'Empfänger und Kategorien sind die der Partnerorganisation, und die Zahlung wird auf dem geteilten Konto gebucht.',
            recordText: 'Die Partnerorganisation hält jede Änderung mit deinem Namen und eurer Organisation fest.',
            tip: 'Eine Datei über 10 MB lässt sich auf einem geteilten Konto nicht hochladen.',
        },
        financeAccount: {
            title: 'Konto',
            subtitle: 'Kontostand und Buchungen eines Kontos',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du ein Konto, das du einsehen darfst oder dessen Bücher du führst. Oben stehen '
                + 'seine Art, die IBAN, dein Zugriff und der Tag, ab dem gebucht wird.',
            yearText: 'Mit den Pfeilen wechselst du das Geschäftsjahr. Alles darunter gilt für das gewählte Jahr.',
            summaryTitle: 'Der Überblick',
            summaryText: 'Die Kacheln zeigen, was zu Beginn des Jahres auf dem Konto war, was hereinkam und hinausging, '
                + 'was zwischen Konten umgebucht wurde, was am Ende dastand und was heute auf dem Konto ist.',
            closedText: 'Ein abgeschlossenes Geschäftsjahr trägt das Abzeichen „abgeschlossen“. In ihm lässt sich '
                + 'nichts mehr buchen oder ändern.',
            bookingsTitle: 'Die Buchungen',
            bookingsText: 'Jede Buchung hat eine Nummer, einen Tag, einen Zahlungspartner, eine Kategorie und einen '
                + 'Betrag. Was hereinkommt, steht grün mit Plus da, was hinausgeht, rot mit Minus. Die Nummer zählt je '
                + 'Konto und Geschäftsjahr und steht überall gleich, etwa 2026-0007. Beginnt euer Geschäftsjahr nicht im '
                + 'Januar, trägt sie beide Jahre, etwa 2026/27-0007.',
            bookkeeperTitle: 'Wenn du die Bücher führst',
            bookText: 'Mit „Buchung erfassen“ trägst du ein, was hereinkam oder hinausging. Den Betrag gibst du immer '
                + 'ohne Vorzeichen ein, die Richtung wählst du oben im Dialog. Die Kategorien passen sich daran an.',
            payeeText: 'Als Zahlungspartner wählst du ein Mitglied, einen Eintrag aus dem Adressbuch oder gibst einen '
                + 'Namen ein.',
            transferText: 'Mit „Umbuchung“ schiebst du Geld auf ein anderes Konto, dessen Bücher du auch führst. Die '
                + 'Buchung erscheint dann auf beiden Konten. Führst du auf einem anderen Konto nur die Bücher eines Topfs, '
                + 'nimmt die Umbuchung diesen Topf als Ziel. Führst du selbst nur die Bücher eines Topfs, schiebst du Geld '
                + 'aus diesem Topf in die anderen Töpfe und Konten, deren Bücher du führst.',
            editText: 'Mit dem Stift änderst du eine Buchung, mit dem Papierkorb löschst du sie. Löschst du eine '
                + 'Umbuchung, verschwindet sie auf beiden Konten. Vorher erscheint eine Rückfrage. Eine gelöschte '
                + 'Buchung bleibt als Lücke unter der Tabelle stehen: mit ihrer Nummer, wann und von wem sie gelöscht '
                + 'wurde, und hinter dem Auge mit ihrem alten Inhalt. Das Uhr-Symbol an jeder Buchung zeigt ihren '
                + 'Verlauf, also wer sie wann angelegt und was geändert hat. Offene Posten, Rechnungen und Erstattungen '
                + 'haben dasselbe Symbol. Gehört eine Buchung zu einer Zeile eines Kontoauszugs, bleiben Datum und Betrag '
                + 'so, wie die Bank sie listet; Kategorie, Zweck, Zahlungspartner und Topf änderst du weiter. Der Dialog '
                + 'führt zur Zeile, wo du die Zuordnung lösen kannst. Das Symbol mit dem Blatt an einer solchen Buchung zeigt, '
                + 'aus welchem Kontoauszug sie stammt; wer die Bücher des ganzen Kontos führt, kommt von dort zur Zeile.',
            receiptText: 'Bei einer Spende stellst du mit dem Beleg-Symbol eine Zuwendungsbestätigung aus. Danach bleibt '
                + 'die Buchung, wie sie ist.',
            openingText: 'Gab es das Konto schon vor Ember, trägst du unter „Kontostand zu Beginn“ ein, ab welchem Tag '
                + 'du buchst und was an diesem Tag auf dem Konto war. Hat das Konto mehrere Töpfe, bekommt der erste Topf, '
                + 'was die Anteile der anderen übrig lassen. Weniger, als die anderen Töpfe halten, geht nicht. Änderst du '
                + 'nur den Tag, bleiben alle Anteile, wie sie sind.',
            statementText: 'Mit „Kontoauszug einlesen“ holst du die Umsätze aus einer Datei deiner Bank. Kontoauszüge, '
                + 'die noch geprüft werden, stehen oben auf der Seite, bis alle ihre Zeilen bestätigt sind. Darunter folgen '
                + 'die fertigen Kontoauszüge, die letzten zehn zuerst, mit „Mehr“ für die nächsten.',
            fundsTitle: 'Töpfe',
            fundsText: 'Hat das Konto mehrere Töpfe, wählst du oben zwischen dem ganzen Konto und einem Topf. Zahlen '
                + 'und Buchungen gelten dann für den gewählten Topf. Jede Buchung gehört zu einem Topf; im Buchungsdialog '
                + 'wählst du ihn, und eine Umbuchung verschiebt Geld auch zwischen zwei Töpfen desselben Kontos.',
            fundsRecordsText: 'Mitgliedsbeiträge, Sammlungen, Rechnungen, Budgets und Zeilen eines Kontoauszugs gehören zu einem Topf '
                + 'des Kontos; ihre Zahlungen werden dort gebucht. Spendenbescheinigungen und Rechnungen '
                + 'stellt der Inhaber des Topfs aus, und der Jahresbericht lässt sich für den gewählten Topf herunterladen.',
            fundsMoveText: 'Wer die Bücher des ganzen Kontos führt, verschiebt eine Buchung mit „In Topf verschieben“ in '
                + 'einen anderen Topf, solange ihr Jahr offen ist. Mehrere Buchungen hakst du links in der Tabelle an und '
                + 'verschiebst sie mit „Ausgewählte verschieben“ auf einmal. Umbuchungen, bestätigte Spenden und Zahlungen '
                + 'offener Posten bleiben in ihrem Topf. Wer nur einen Topf führt, bucht nur dort und sieht keine '
                + 'Kontoauszüge, keinen Jahresabschluss und nicht den Beginn der Bücher.',
            openItemsText: 'Unter „Offene Posten“ steht, was auf diesem Konto noch zu zahlen oder zu bekommen ist: offene '
                + 'Rechnungen, Beiträge und die Beiträge, die eine Partnerorganisation hier kassiert. Jede Zeile zeigt Betrag, offenen '
                + 'Rest und Fälligkeit. Wer die Bücher führt, bucht dort eine Zahlung, auch in Teilen, und nimmt unter '
                + '„Zahlungen“ eine einzelne Zahlung zurück. Eine Buchung, die einen offenen Posten bezahlt, nimmt man dort '
                + 'zurück, nicht in der Buchungsliste.',
            expectedText: 'Kassiert eine Partnerorganisation Beiträge auf diesem Konto, werden Zeilen mit ihrem Kürzel beim Einlesen '
                + 'erkannt, gebucht und an die Partnerorganisation gemeldet. In der Durchsicht '
                + 'des Kontoauszugs nimmt sie der Kassenwart zurück; auch das erfährt die Partnerorganisation.',
            yearCloseTitle: 'Jahresabschluss und Prüfung',
            yearCloseText: 'Ist ein Geschäftsjahr vorbei, schließt es der Kassenwart des Kontos ab. Dazu gibst du '
                + 'den Kontostand zum Jahresende ein, wie ihn der Kontoauszug oder die gezählte Kasse zeigt. Passt er zu '
                + 'den Buchungen, ist das Jahr abgeschlossen: es nimmt keine Buchungen mehr an, und das nächste Jahr '
                + 'beginnt mit diesem Stand.',
            yearCloseChecksText: 'Abschließen lässt sich ein Jahr erst, wenn es vorbei ist, alle früheren Jahre mit '
                + 'Buchungen abgeschlossen sind und keine Rechnung dieses Jahres mehr im Eingang liegt, auch kein Beleg '
                + 'einer beantragten Erstattung. Offene Beiträge halten den Abschluss nicht auf: sie sind nie gebucht '
                + 'worden und bleiben als Beiträge offen. Was noch fehlt, steht im Kasten.',
            yearReportText: 'Jeder, der das Konto einsehen darf, lädt den Jahresbericht als PDF: Stand zu Beginn und am '
                + 'Ende, Einnahmen und Ausgaben nach Kategorie, die Budgets des Kontos gegen das Ist und alle Buchungen. '
                + 'Wurden Buchungen nach ihrem Buchungstag geändert oder gelöscht, führt der Bericht sie unter '
                + '„Änderungen“ auf, mit Person und Zeitpunkt. '
                + 'Die Prüfungsunterlagen als ZIP enthalten dazu die Buchungen als CSV und die Dateien der bezahlten '
                + 'Rechnungen, benannt nach der Buchungsnummer. So brauchen die Kassenprüfer nur Lesezugriff. Die Belege '
                + 'ausgezahlter Erstattungen sind Unterlagen der Mitglieder und liegen nur im ZIP derer, die die Bücher des '
                + 'Kontos führen; wer das Konto nur einsieht, bekommt die Buchung ohne den Beleg. Ebenso liegen '
                + 'Rechnungen und Zuwendungsbestätigungen, die die Organisation selbst ausgestellt hat, nur in deren ZIP, weil '
                + 'sie die Anschrift des Empfängers enthalten; ihre Nummern stehen für alle in der CSV. Im Bericht ist ein Beleg '
                + 'nur dort vermerkt, wo er im ZIP liegt. Solange das Jahr offen ist, ist der Bericht als Entwurf '
                + 'gekennzeichnet.',
            fundReportText: 'Wer nur einen Topf des Kontos einsieht, lädt Bericht und Prüfungsunterlagen dieses Topfs. '
                + 'Den Abschluss des Jahres sieht er nicht, denn der gilt für das ganze Konto.',
            holderReportText: 'Siehst du alle Konten und Töpfe eines Kontoinhabers ein, lädst du daneben seinen '
                + 'Jahresbericht: je ein Abschnitt für seine Konten mit den Töpfen, die ihm gehören, und für jeden seiner '
                + 'Töpfe auf dem Konto eines anderen Inhabers, dazu seine Summen und die nachträglichen Änderungen. Ein '
                + 'Abschnitt, dessen Konto das Jahr noch nicht abgeschlossen hat, ist als vorläufig markiert.',
            reopenText: 'Wer die Finanzen einrichtet, kann ein abgeschlossenes Jahr wieder öffnen, immer nur das letzte '
                + 'abgeschlossene. Dafür braucht es einen Grund; er bleibt mit Datum und Namen beim Jahr stehen. Die '
                + 'abgeschlossenen Jahre eines Kontos stehen dafür auch in der Einrichtung des Kontos, mit Datum und Namen, '
                + 'aber ohne Beträge.',
            tip: 'Im Adressbuch angelegte Zahlungspartner sparen Tipparbeit, weil Name und Bankverbindung schon '
                + 'hinterlegt sind.',
        },
        financeStatement: {
            title: 'Kontoauszug',
            subtitle: 'Umsätze aus einer Datei der Bank prüfen und buchen',
            whatIs: 'Was ist das?',
            whatIsText: 'Statt jede Buchung abzutippen, lädst du den Kontoauszug aus dem Onlinebanking herunter und '
                + 'liest ihn bei dem Konto ein. Das geht nur für Konten, deren Bücher du führst. Ember verbindet sich '
                + 'dabei nie mit deiner Bank.',
            filesTitle: 'Welche Dateien gehen?',
            filesText: 'Am besten geht eine CAMT.053-Datei, die jede deutsche Bank anbietet. Sie braucht keine weiteren '
                + 'Angaben. Hat das Konto eine IBAN, muss die Datei zu dieser IBAN gehören.',
            csvText: 'Eine CSV-Datei der DKB, einer Volksbank, einer Sparkasse oder der ING wird von allein erkannt. Bei '
                + 'anderen Banken wählst du „Spalten selbst wählen“ und gibst an, welche Spalte den Buchungstag und den '
                + 'Betrag enthält, und wenn vorhanden den Verwendungszweck, den Namen, die IBAN und die Referenz. Diese '
                + 'Auswahl merkt sich das Konto für die nächste Datei.',
            knownText: 'Zeilen, die schon einmal eingelesen wurden, werden ausgelassen. Überschneiden sich zwei Dateien, '
                + 'entsteht also nichts doppelt.',
            reviewTitle: 'Die Zeilen prüfen',
            reviewText: 'Jede Zeile zeigt Tag, Namen, Verwendungszweck und Betrag, wie die Bank sie listet. Darunter steht '
                + 'ein Vorschlag, was mit ihr passiert:',
            payText: 'Rechnung oder Beitrag bezahlen: Eine offene Rechnung oder ein offener Beitrag des Kontos, kurz ein '
                + 'offener Posten, passt zum Betrag, der noch offen ist, und geht in dieselbe Richtung. In der Zeile '
                + 'stehen die Rechnungsnummer, der Name oder die IBAN des Zahlungspartners, der Verwendungszweck des '
                + 'Beitrags oder der Name der Sammlung. Bestätigt wird der Posten mit dem Betrag der Zeile bezahlt, '
                + 'wie auf seiner eigenen Seite. Ist der Betrag kleiner, bleibt der Rest offen; mehr als offen ist, lässt '
                + 'sich nicht zahlen. Zwei Zeilen bezahlen denselben Posten nicht in einem Schritt. Eine freigegebene '
                + 'Erstattung steht auch in der Auswahl. Die eigene Erstattung zahlt eine andere Person aus, deshalb wird '
                + 'sie dir nicht angeboten.',
            duesText: 'Steht das Kürzel eines offenen Beitrags im Verwendungszweck, wird die Zeile schon beim Einlesen als '
                + 'Zahlung dieses Beitrags gebucht, gleich von wem und auch als Teilzahlung, und trägt den Hinweis „Per '
                + 'Kürzel gebucht“. Mehr als offen ist, bleibt zur Durchsicht.',
            linkText: 'Einer vorhandenen Buchung zuordnen: Am selben Tag wurde der gleiche Betrag schon von Hand gebucht. '
                + 'Die Zeile wird dieser Buchung zugeordnet, eine zweite Buchung entsteht nicht.',
            bookText: 'Neu buchen: Für alles andere. Gehört die IBAN zu einem Eintrag im Adressbuch oder zu einem '
                + 'Mitglied, wird für sie gebucht, und die Kategorie der letzten Buchung mit ihnen ist schon gewählt. '
                + 'Sonst wählst du die Kategorie selbst.',
            ignoreText: 'Auslassen: Die Zeile wird nicht gebucht, aber gemerkt, damit sie beim nächsten Mal nicht '
                + 'wieder erscheint.',
            confirmTitle: 'Bestätigen',
            confirmText: 'Erst beim Bestätigen wird gebucht. Bestätigt werden alle Zeilen, bei denen nichts mehr fehlt, '
                + 'und zwar alle zusammen: Klappt eine nicht, zum Beispiel weil ihr Geschäftsjahr abgeschlossen ist, '
                + 'bleibt alles, wie es war. Zeilen, bei denen noch etwas fehlt, bleiben für später.',
            discardText: 'Solange keine Zeile bestätigt ist, kannst du den Kontoauszug verwerfen.',
            doneTitle: 'Fertige Kontoauszüge',
            doneText: 'Sind alle Zeilen bestätigt, ist der Kontoauszug fertig. Er bleibt beim Konto unter „Fertige '
                + 'Kontoauszüge“ und zeigt seine Zeilen nur noch an. Jede gebuchte oder zugeordnete Zeile führt zu ihrer Buchung und, wenn '
                + 'sie eine Rechnung oder einen Beitrag bezahlt hat, auch dorthin. „Zum Konto“ führt zurück.',
            unmatchTitle: 'Zuordnung lösen',
            unmatchText: 'Jede bestätigte Zeile hat „Zuordnung lösen“. Vorher erscheint eine Rückfrage, was mitgeht: Eine '
                + 'Zahlung auf einen offenen Posten wird zurückgenommen, eine aus der Zeile entstandene Buchung entfernt, '
                + 'eine zugeordnete Buchung bleibt stehen, und eine ausgelassene Zeile kommt zurück. Danach wartet die '
                + 'Zeile wieder auf Durchsicht, auch in einem schon fertigen Kontoauszug. In einem abgeschlossenen '
                + 'Geschäftsjahr geht das nicht. Löschst du eine zugeordnete Buchung auf der Seite des Kontos, wartet '
                + 'ihre Zeile ebenso wieder.',
            tip: 'Lies Kontoauszüge regelmäßig ein, etwa jeden Monat. Dann bleiben die Listen kurz, und offene '
                + 'Rechnungen werden schnell als bezahlt erkannt.',
        },
        financeInvoices: {
            title: 'Rechnungen',
            subtitle: 'Vom Eingang bis zur Zahlung',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier liegen die Rechnungen der Organisation in drei Reitern. Im Eingang warten Dateien, die noch '
                + 'geprüft werden. Unter Eingehend stehen die erhaltenen Rechnungen und die Belege von Erstattungen, unter '
                + 'Ausgehend die gestellten, ob hochgeladen oder hier ausgestellt. Jede Rechnung ist eine Datei, zu der nach '
                + 'und nach Konto, Betrag und Kategorie kommen.',
            whoText: 'Eine Rechnung auf einem Konto sieht, wer das Konto einsehen darf. Rechnungen im Eingang ohne '
                + 'Konto sehen alle, die den Eingang sortieren: die Kassenwarte ganzer Konten und wer die Finanzen '
                + 'einrichtet. Den Reiter Eingang hat außerdem, wer dort eine Rechnung seines Kontos oder Topfs liegen hat.',
            uploadTitle: 'Rechnungen in den Eingang legen',
            uploadText: 'Wähle im Reiter Eingang, ob die Rechnungen erhalten oder gestellt sind, und ziehe die Dateien in '
                + 'das Feld oder wähle sie aus. Jede Datei wird eine Rechnung im Eingang.',
            mailText: 'Rechnungen können auch per Mail ankommen: Unter Verwalten im Post-Import legt eine Regel für den '
                + 'Rechnungseingang jeden passenden Anhang als Rechnung in den Eingang.',
            noticesText: 'Wer den Eingang sortiert, bekommt eine Benachrichtigung, wenn neue Rechnungen dort ankommen: hochgeladen, '
                + 'per Mail abgelegt, bei einer Beschaffung hochgeladen oder von einer Partnerorganisation. Solange sie ungelesen ist, kommt keine weitere. Drei Tage vor der Fälligkeit einer erhaltenen '
                + 'Rechnung und am Tag nach der Fälligkeit einer gestellten, die noch offen ist, bekommen die Kassenwarte ihres '
                + 'Kontos oder Topfs eine Benachrichtigung. In der Seitenleiste steht, wie viele Rechnungen auf dich warten.',
            readingTitle: 'Was aus der Datei gelesen wird',
            readingText: 'Ist eine Rechnung eine E-Rechnung (ZUGFeRD oder Factur-X als PDF, XRechnung als XML), '
                + 'werden Rechnungsnummer, Rechnungsdatum, Fälligkeit, Bruttobetrag, Umsatzsteuer und der Name des '
                + 'Rechnungsstellers aus ihr übernommen, bei einer erhaltenen Rechnung auch IBAN und BIC. Trägt die erste '
                + 'Seite einer erhaltenen Rechnung einen Zahlungscode (GiroCode), werden Empfänger, IBAN und Betrag aus ihm '
                + 'gelesen.',
            addressBookText: 'Gehört die gelesene IBAN zu keinem Eintrag im Adressbuch, bietet die Rechnung „Ins Adressbuch '
                + 'übernehmen“ an. Der Eintrag wird mit Name, IBAN und BIC vorbelegt; nach dem Speichern wird er der '
                + 'Zahlungspartner der Rechnung, solange sie noch keinen hat.',
            readingRulesText: 'Gelesen wird nur, was die Datei genau enthält; aus dem Text wird nichts erraten. Die Werte '
                + 'füllen nur leere Felder, und was jemand einträgt, bleibt. Gehört die IBAN zu genau einem Eintrag im '
                + 'Adressbuch, wird dieser als Zahlungspartner gewählt. Betrag und Umsatzsteuer werden nur in Euro übernommen, '
                + 'ein Steuersatz nur, wenn die Rechnung einen einzigen hat.',
            listTitle: 'Die Liste',
            tabsText: 'Die Seite öffnet im Eingang, wenn dort etwas liegt, sonst im ersten Reiter mit offenen Rechnungen. '
                + 'Jeder Reiter behält seine eigenen Filter. Über die Spalte Stand zeigst du etwa nur die offenen oder '
                + 'die teilweise bezahlten.',
            columnsText: 'Ein roter Pfeil nach links steht für eine erhaltene Rechnung, ein grüner nach rechts für eine gestellte. Ist eine '
                + 'offene Rechnung überfällig, steht ihr Fälligkeitstag rot da. Klicke auf den Namen, um sie zu öffnen.',
            originText: 'Die Spalte Herkunft markiert, was nicht einfach hochgeladen wurde: eine hier ausgestellte '
                + 'Rechnung, eine Rechnung für einen Beitrag, eine Sammelrechnung an eine Partnerorganisation und den '
                + 'Beleg einer Erstattung. Daneben stehen Konto, '
                + 'Kategorie und der Stand: im Eingang, offen, teilweise bezahlt, bezahlt oder storniert.',
            newTitle: 'Eine Ausgangsrechnung anlegen',
            newText: 'Im Reiter Ausgehend legt „Neue Ausgangsrechnung“ eine Rechnung an. Wer die Bücher eines Kontos oder '
                + 'Topfs führt, stellt sie hier aus. Wer den Eingang sortiert, lädt stattdessen eine fertige Rechnung als '
                + 'Datei hoch; sie landet im Eingang. Wer beides darf, wählt.',
            numbersText: 'Eine ausgestellte Rechnung entsteht aus der Vorlage für Rechnungen und bekommt je Kontoinhaber '
                + 'und Jahr eine laufende Nummer wie RE-2026-0012. Eine vergebene Nummer wird nie wieder vergeben.',
            issueText: 'Beim Ausstellen wählst du Empfänger, das Konto, auf das gezahlt wird, die Kategorie und den '
                + 'Zweck, den die Überweisung angibt. Wer nur die Bücher eines Topfs führt, stellt Rechnungen für diesen '
                + 'Topf aus, mit seinem Inhaber als Aussteller. Die Rechnung steht danach offen unter Ausgehend, bis eine '
                + 'Zahlung sie begleicht.',
            issuePositionsText: 'Was die Rechnung berechnet, trägst du als Positionen ein: Bezeichnung, Menge, Einheit und '
                + 'Einzelpreis ohne Umsatzsteuer, etwa 2,5 Tage Saalmiete zu 40,00 €. Mit dem Plus kommt eine Position '
                + 'dazu, mit dem Papierkorb fällt eine weg, und mit den Pfeilen änderst du die Reihenfolge. Darunter '
                + 'steht laufend, was die Rechnung ausmacht.',
            issueVatText: 'Ist der Kontoinhaber umsatzsteuerpflichtig, wählst du je Position 0, 7 oder 19 %. Die Rechnung '
                + 'zeigt dann den Nettobetrag, die Umsatzsteuer je Steuersatz und den Gesamtbetrag. Ist er es nicht, '
                + 'gibt es keinen Steuersatz: Die Rechnung weist keine Umsatzsteuer aus und trägt stattdessen seinen '
                + 'Hinweis zur Umsatzsteuer. Fehlt dieser Hinweis, lässt sich die Rechnung erst nach dem Eintragen '
                + 'beim Kontoinhaber ausstellen.',
            issueTotalText: 'Was gezahlt, gebucht und gestempelt wird, ist immer der Gesamtbetrag. Gerundet wird je Position '
                + 'auf den Cent und die Umsatzsteuer einmal je Steuersatz, genau wie auf der gedruckten Rechnung.',
            issueDuesText: 'Für einen offenen Beitrag stellst du die Rechnung auf der Seite seiner Liste aus. Sie gilt als '
                + 'bezahlt, sobald der Beitrag ganz bezahlt ist. Wird der Beitrag erlassen, wird die Rechnung storniert; '
                + 'ist er danach wieder offen, stellst du eine neue aus.',
            keptText: 'Eine ausgestellte Rechnung bleibt, wie sie ist: Sie lässt sich weder ändern noch löschen, nur '
                + 'endgültig stornieren.',
            tip: 'Lege eine Rechnung gleich nach dem Erhalt in den Eingang. So geht keine verloren, auch wenn sie erst '
                + 'später geprüft wird.',
        },
        financeInvoice: {
            title: 'Rechnung',
            subtitle: 'Eine Rechnung prüfen und freigeben',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Links siehst du die Datei der Rechnung, rechts, was über sie bekannt ist. Ein PDF oder ein Bild '
                + 'erscheint gleich hier, jede Datei kannst du auch speichern.',
            statusText: 'Oben steht, wo die Rechnung steht: im Eingang, offen, teilweise bezahlt, bezahlt oder storniert. '
                + 'Daneben ist markiert, wenn sie hier ausgestellt wurde, für einen Beitrag, als Sammelrechnung an eine '
                + 'Partnerorganisation oder als Beleg einer Erstattung. „Zurück“ führt auf die Seite, von der du sie '
                + 'geöffnet hast.',
            documentTitle: 'Eine ausgestellte Rechnung',
            documentText: 'Eine hier ausgestellte Rechnung zeigt ihre Nummer und wann sie zuletzt per E-Mail verschickt '
                + 'wurde. Wer die Bücher ihres Kontos oder Topfs führt, speichert ihr PDF und schickt sie mit „Per E-Mail '
                + 'senden“ an den Empfänger oder an eine andere Adresse, solange sie nicht storniert ist. Stornieren ist '
                + 'bei ihr endgültig; für einen Beitrag wird danach eine neue Rechnung ausgestellt.',
            formTitle: 'Die Angaben',
            formText: 'Trage Richtung, Konto, Kategorie, Zahlungspartner, Rechnungsnummer und die Tage ein. Als Konto '
                + 'stehen die Konten zur Wahl, deren Bücher du führst.',
            vatText: 'Gibst du Bruttobetrag und Steuersatz ein, wird die Umsatzsteuer vorgeschlagen. Steht auf der '
                + 'Rechnung ein anderer Betrag, trage ihn ein.',
            positionsText: 'Eine Rechnung, die die Organisation selbst ausgestellt hat, zeigt ihre Positionen mit Menge, '
                + 'Einheit, Einzelpreis und Betrag, darunter was sie zusammen ausmachen: mit Umsatzsteuer je Steuersatz, '
                + 'wenn der Kontoinhaber umsatzsteuerpflichtig ist, sonst nur den Gesamtbetrag.',
            actionsTitle: 'Freigeben, stornieren, löschen',
            approveText: 'Mit „Prüfen und freigeben“ holst du die Rechnung aus dem Eingang. Dafür braucht sie ein Konto, '
                + 'dessen Bücher du führst, einen Betrag und eine Kategorie. Danach wartet sie auf die Zahlung.',
            cancelText: 'Eine offene Rechnung stornierst du, eine stornierte öffnest du wieder. Löschen entfernt die '
                + 'Rechnung mit ihrer Datei, vorher erscheint eine Rückfrage.',
            readOnlyText: 'Die Seite zeigt nur die Knöpfe für das, was du mit der Rechnung tun darfst. Darfst du das Konto '
                + 'nur einsehen, siehst du die Angaben ohne Formular und ohne Knöpfe. Wer nur den Eingang sortiert und '
                + 'keine Bücher führt, ordnet Rechnungen zu, gibt sie aber nicht frei.',
            payTitle: 'Bezahlen',
            payText: 'Ist eine Rechnung offen und führst du die Bücher ihres Kontos, bezahlst du sie mit „Bezahlen“. '
                + 'Wähle den Tag, prüfe den Betrag und den Verwendungszweck. Der Betrag ist mit dem offenen Rest '
                + 'vorbelegt; ein kleinerer Betrag ist eine Teilzahlung. Die Zahlung wird mit Kategorie und '
                + 'Zahlungspartner der Rechnung auf dem Konto gebucht. Bis der volle Betrag bezahlt ist, zeigt die Seite '
                + 'das Gezahlte, den offenen Rest und jede Zahlung.',
            payCodeText: 'Ist die IBAN des Empfängers bekannt, aus dem Adressbuch oder aus der E-Rechnung, zeigt der '
                + 'Dialog einen Zahlcode über den Betrag mit der Rechnungsnummer als Verwendungszweck. Deine Banking-App '
                + 'füllt damit die Überweisung aus.',
            budgetText: 'Unter den Angaben steht, auf welches Budget die Zahlung zählt: das passende Budget für Konto, '
                + 'Kategorie und Geschäftsjahr, wie es der Haushaltsplan rechnet. Siehst du dieses Budget nicht, steht '
                + 'dort das nächste darüber, das du siehst. Passt keins, steht auch das dort.',
            stampText: 'Ist die Rechnung ganz bezahlt, bekommt ein PDF einen Stempel mit Tag, Konto und allen Buchungen. Die Seite zeigt dann die '
                + 'gestempelte Kopie, mit „Original zeigen“ siehst du die Datei, wie sie ankam. Auf dem Konto führt die '
                + 'Buchung mit „Rechnung“ zurück zur Rechnung.',
            undoText: 'Jede Zahlung lässt sich einzeln mit „Zahlung zurücknehmen“ zurücknehmen. Ihre Buchung wird '
                + 'gelöscht, und war die Rechnung damit ganz bezahlt, ist sie wieder offen. Vorher erscheint eine '
                + 'Rückfrage. In einem abgeschlossenen Geschäftsjahr geht das nicht mehr.',
            keepText: 'Eine Rechnung mit einer Zahlung gehört zu den Büchern. Sie lässt sich erst zehn Jahre nach dem '
                + 'Ende des Geschäftsjahres ihrer letzten Zahlung löschen. Erst dann bietet die Seite „Löschen“ an. '
                + 'Die Buchungen bleiben dabei mit Nummer und Zahlungspartner erhalten.',
            readingText: 'Wurde beim Eingang etwas aus der Datei gelesen, steht es oben im Kasten „Aus der E-Rechnung gelesen“ '
                + 'oder „Aus dem Zahlungscode gelesen“. Hat jemand einen Wert seitdem geändert, steht „seitdem geändert“ '
                + 'daneben. Der Kasten hilft beim Prüfen, die Angaben im Formular gelten.',
            eInvoiceDocumentText: 'Kam eine E-Rechnung nur als XML-Datei, zeigt die Seite an der Stelle der Vorschau die '
                + 'Rechnung so, wie sie gedruckt aussähe: Absender, Nummer und Daten, die einzelnen Positionen mit Menge, '
                + 'Einzelpreis und Steuersatz, die Summen und die Bankverbindung.',
            procurementsTitle: 'Beschaffungen auf der Rechnung',
            procurementsText: 'Wurde auf der Rechnung Ausrüstung beschafft, sind die Beschaffungen darunter aufgelistet, '
                + 'jede mit ihrem Preis. Die Liste sehen alle, die auch die Beschaffungen sehen. '
                + 'Ein Klick führt zur Beschaffung. Verknüpft wird eine Rechnung auf der Seite '
                + '„Beschaffung“ im Inventar.',
            tip: 'Die Rechnungsnummer und der Fälligkeitstag helfen später beim Bezahlen und beim Abgleich mit dem '
                + 'Kontoauszug.',
        },
        financeDocuments: {
            title: 'Bestätigungen',
            subtitle: 'Zuwendungsbestätigungen ausstellen und verschicken',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier stehen alle Zuwendungsbestätigungen, die die Kontoinhaber der Organisation ausgestellt '
                + 'haben, mit Nummer, Empfänger, Betrag und wann sie zuletzt verschickt wurden. Ausgestellte Rechnungen '
                + 'stehen bei den Rechnungen unter Ausgehend.',
            whoText: 'Eine Bestätigung sieht und verschickt, wer die Bücher aller Konten oder Töpfe führt, die sie '
                + 'betrifft. Zuwendungsbestätigungen stellen nur die Kassenwarte ganzer Konten aus.',
            templatesTitle: 'Vorlagen und Nummern',
            templatesText: 'Jedes Dokument entsteht aus einer Dokumentvorlage. Wer die Finanzen einrichtet, legt im Editor '
                + 'unter „Art der Vorlage“ fest, dass sie Rechnungen, Zuwendungsbestätigungen oder Sammelbestätigungen '
                + 'erstellt. Je Art ist genau eine Vorlage in Gebrauch, und jedes Dokument dieser Art entsteht aus ihr, '
                + 'ohne dass jemand eine wählt. Der Dialog zum Ausstellen zeigt, welche es ist, und weist gleich darauf '
                + 'hin, wenn für die Art noch keine eingerichtet ist. Dann bietet die Vorlage die Werte unter „Finanzen“ an, etwa Nummer, '
                + 'Betrag, Betrag in Worten, Empfänger und die Angaben zum Freistellungsbescheid.',
            numbersText: 'Rechnungen bekommen je Kontoinhaber und Jahr eine laufende Nummer wie RE-2026-0012, '
                + 'Zuwendungsbestätigungen eine eigene wie SP-2026-0007. Eine vergebene Nummer wird nie wieder vergeben.',
            receiptsTitle: 'Zuwendungsbestätigungen',
            receiptsText: 'Zuwendungen sind Einnahmen in einer Kategorie, bei der in der Einrichtung „Zuwendungsbestätigungen“ '
                + 'eingeschaltet ist. Für eine solche Buchung stellst du auf der Seite des Kontos eine '
                + 'Zuwendungsbestätigung aus, sofern beim Kontoinhaber ein Freistellungsbescheid eingetragen ist. Hat eine '
                + 'erziehungsberechtigte Person für ein Mitglied gezahlt, wählst du sie als Zuwendenden. Jede Zuwendung wird nur einmal bestätigt, '
                + 'und eine bestätigte Buchung bleibt, wie sie ist: Die Buchungsliste zeigt statt Ändern und Löschen die '
                + 'Nummer der Bestätigung. In der Liste steht bei jeder Bestätigung, welche Buchungen sie bestätigt; jede '
                + 'führt zu ihrer Buchung im Konto.',
            collectiveText: 'Eine Sammelbestätigung fasst alle noch nicht bestätigten Spenden eines Mitglieds oder Eintrags '
                + 'aus dem Adressbuch in einem Jahr zusammen, über alle Konten des Kontoinhabers. Ausstellen kann sie '
                + 'nur, wer die Bücher all dieser Konten führt. Jede Zuwendungsbestätigung trägt das Datum von heute, '
                + 'damit sie nie vor der Spende datiert ist. Wer im Januar die Sammelbestätigung für das Vorjahr '
                + 'ausstellt, bekommt deshalb eine Nummer des neuen Jahres. Eine Spende, die erst nach heute gebucht '
                + 'ist, lässt sich noch nicht bestätigen.',
            mailTitle: 'Verschicken und Aufbewahren',
            mailText: 'Über das Menü mit den drei Punkten geht eine Bestätigung als PDF über den E-Mail-Versand der Organisation an den Empfänger oder '
                + 'an eine Adresse, die du eingibst. Jeder Versand wird mit Zeit und Adresse festgehalten.',
            keptText: 'Ausgestellte Bestätigungen bleiben gespeichert und lassen sich weder ändern noch löschen, wie es '
                + 'die Aufbewahrungsfrist für Buchungsbelege verlangt.',
            tip: 'Prüfe eine neue Vorlage mit einem ersten Dokument an dich selbst, bevor du sie für Empfänger verwendest.',
        },
        financeDues: {
            title: 'Beiträge',
            subtitle: 'Mitgliedsbeiträge, Sammlungen und Teilnahmebeiträge planen und einsammeln',
            whatIs: 'Was ist das?',
            whatIsText: 'Eine Sammlung legt fest, was die Mitglieder einmal zahlen, bis wann und auf welches Konto. '
                + 'Für jedes Mitglied steht darunter ein Beitrag: offen, bezahlt oder erlassen. Ein offener Beitrag nach '
                + 'dem Fälligkeitsdatum ist überfällig.',
            whoText: 'Die Seite sieht, wer ein Konto liest, auf das Beiträge gezahlt werden. Wer bei dem Konto die Bücher '
                + 'führt, legt Sammlungen an und bucht Zahlungen.',
            planTitle: 'Eine Sammlung anlegen',
            planText: 'Gib der Sammlung einen Namen, ein Jahr, einen Betrag und ein Fälligkeitsdatum. Wähle das Konto und die '
                + 'Kategorie, auf die die Zahlungen gebucht werden. Unter „Wer zahlt“ wählst du Gruppen, Tags oder '
                + 'einzelne Mitglieder; ohne Auswahl zahlen alle aktuellen Mitglieder.',
            ratesText: 'Mit einem abweichenden Betrag zahlen die Mitglieder einer Gruppe oder mit einem Tag stattdessen einen '
                + 'anderen Betrag, etwa die Jugend. Wer zu mehreren gehört, zahlt den niedrigsten davon, wer zu keiner den vollen '
                + 'Betrag. Ein Klick auf den Namen öffnet die Liste.',
            feeTitle: 'Mitgliedsbeiträge',
            feeText: 'Einen Mitgliedsbeitrag legst du einmal an. Jedes Jahr am Tag der Anforderung '
                + 'eröffnet er das neue Jahr: alle, die dann zahlen, bekommen ihren Beitrag mit Empfänger, IBAN, '
                + 'Verwendungszweck und Zahlcode. Frühere Jahre bleiben lesbar. Bleibt die Eröffnung '
                + 'über den Jahreswechsel aus, wird das alte Jahr nachgeholt, mit der Zahlungsaufforderung, aber ohne '
                + 'Erinnerung.',
            feeDatesText: 'Tag der Anforderung und Fälligkeitstag gibst du als Tag und Monat an; den 29. Februar gibt es nicht. '
                + 'Das erste Jahr ist „ab diesem Jahr“ oder „ab nächstem Jahr“. Ist der Tag der Anforderung in diesem Jahr '
                + 'schon vorbei, beginnt der Beitrag ohne Wahl im nächsten, damit kein Jahr doppelt verlangt wird.',
            feeJoinText: 'Wer bis zum Fälligkeitstag dazukommt, zahlt im selben Jahr. Für einen späteren Eintritt legt der '
                + 'Beitrag fest, ob erst ab dem nächsten Jahr oder schon im Jahr des Eintritts gezahlt wird. Es zählt das '
                + 'Eintrittsdatum des Mitglieds, bei einer neuen Gruppe oder einem neuen Tag der Tag der Änderung. Wer per '
                + 'Import nach dem Fälligkeitstag dazukommt, zahlt bei „ab dem nächsten Jahr“ nichts, auch mit früherem '
                + 'Eintrittsdatum.',
            feeLeaveText: 'Gehört jemand vor dem Fälligkeitstag nicht mehr zu den Zahlenden, wird ein Beitrag ohne Zahlung '
                + 'erlassen. Ist schon etwas bezahlt, bleibt der Beitrag stehen und zeigt „Nicht mehr zahlend seit …“ mit dem offenen '
                + 'Rest, den du erlässt oder einforderst. Kommt das Mitglied zurück, gilt der Beitrag wieder.',
            feeReminderText: 'Am Tag nach dem Fälligkeitstag bekommt jedes Mitglied, das noch etwas schuldet, eine einzige '
                + 'Erinnerung mit den Zahlungsdaten. Archivierst du einen Mitgliedsbeitrag, eröffnet er keine Jahre '
                + 'mehr; die bisherigen bleiben. Nimmst du ihn wieder in Gebrauch, holt er die Jahre dazwischen nicht nach.',
            missingTitle: 'Wer noch fehlt',
            missingText: 'Unter „Offene Beiträge“ stehen alle Beiträge, die noch nicht bezahlt sind. Eine '
                + 'Zahlung buchst du direkt hier mit dem Geldschein.',
            memberTitle: 'Für die Mitglieder',
            memberText: 'Jedes Mitglied sieht seine Beiträge in der Übersicht der Finanzen, mit Empfänger, IBAN, '
                + 'Verwendungszweck und einem Zahlcode für die Banking-App.',
            noticeText: 'Ein Mitglied wird benachrichtigt, wenn es einen Beitrag zu zahlen hat, mit den Zahlungsdaten, und '
                + 'wenn sein Beitrag ganz bezahlt ist.',
            tip: 'Hat das Konto der Beiträge eine IBAN, können die Mitglieder mit dem Zahlcode überweisen, ohne etwas '
                + 'abzutippen.',
            eventTitle: 'Teilnahmebeiträge',
            eventText: 'Auf der Seite eines Termins verlangt, wer den Termin bearbeiten darf und die Bücher eines Kontos '
                + 'führt, mit „Teilnahmebeitrag verlangen“ einen Beitrag für dieses Datum. Die Zahlungsaufforderung erscheint '
                + 'hier als Teilnahmebeitrag mit einem Knopf zum Termin.',
            eventFollowText: 'Wer für das Datum zusagt, schuldet den Beitrag. Wer sich abmeldet und noch nichts bezahlt hat, '
                + 'steht auf „Abgemeldet“ und zahlt nichts mehr; Bezahltes bleibt stehen. Wer einen Beitrag von Hand erlässt '
                + 'oder wieder verlangt, behält die Entscheidung, bis das Mitglied seine Zusage ändert.',
            partnerTitle: 'Auf dem Konto einer Partnerorganisation kassieren',
            partnerText: 'Teilt eine Partnerorganisation ein Konto oder einen Topf mit euch, damit ihr dort die Bücher führt, steht es '
                + 'beim Anlegen unter „Konten von Partnerorganisationen“. Die Beiträge bleiben bei euch, mit euren Mitgliedern, '
                + 'ihren Referenzen und dem Zahlcode. Die Kategorie ist die der Partnerorganisation.',
            partnerPaidText: 'Die Partnerorganisation bucht eine Zahlung mit der Referenz beim Einlesen ihres Kontoauszugs und meldet sie '
                + 'hierher zurück, dann steht der Beitrag als bezahlt da. Eine Barzahlung trägst du wie gewohnt ein; sie wird bei '
                + 'der Partnerorganisation gebucht. Eine Rechnung zu solchen Beiträgen stellt eure Organisation nicht aus.',
        },
        financeDuesFee: {
            title: 'Mitgliedsbeitrag',
            subtitle: 'Ein Beitrag, der jedes Jahr verlangt wird',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Oben stehen Konto, voller Betrag, Tag der Anforderung und Fälligkeitstag des Beitrags und das erste '
                + 'Jahr. Darunter wählst du ein Jahr; die Seite öffnet mit dem laufenden. Jedes Jahr zeigt seine Beiträge wie '
                + 'eine Sammlung.',
            periodTitle: 'Ein Jahr verwalten',
            periodText: 'Zahlungen buchst du wie bei einer Sammlung. Wer in einem Jahr zahlt, legen die Zahlenden des Beitrags '
                + 'fest; Mitglieder fügst du hier nicht von Hand hinzu und entfernst sie nicht. Wer nicht zahlen soll, bekommt '
                + 'seinen Beitrag erlassen.',
            leftText: 'Ein Beitrag mit „Nicht mehr zahlend seit …“ gehört zu jemandem, der nicht mehr zu den Zahlenden gehört, aber schon '
                + 'etwas bezahlt hat. Daneben steht, was noch offen ist. „Erinnert am …“ zeigt, wann die Erinnerung nach dem '
                + 'Fälligkeitstag verschickt wurde.',
            changeTitle: 'Den Beitrag ändern',
            changeText: 'Im Menü bearbeitest du den Beitrag. Eine Änderung gilt ab dem nächsten Jahr, das eröffnet wird; eröffnete Jahre behalten '
                + 'Betrag, abweichende Beträge und Fälligkeit. Das Konto bleibt, das erste Jahr nur, bis ein Jahr eröffnet ist. '
                + 'Archivieren hält den Beitrag an, „Wieder in Gebrauch nehmen“ setzt ihn fort, und löschen lässt er sich, '
                + 'solange er kein Jahr eröffnet hat.',
            periodChangeText: 'Eine Änderung am Beitrag erreicht erst das nächste Jahr. Einen Fehler im laufenden Jahr '
                + 'korrigierst du mit „Jahr bearbeiten“ am Jahr selbst: Betrag, Fälligkeit, abweichende Beträge und ob '
                + 'Mitglieder mehr zahlen dürfen; das Jahr bleibt.',
            tip: 'Ein abweichender Betrag gilt für eine Gruppe oder einen Tag. Wer zu mehreren gehört, zahlt den niedrigsten.',
        },
        financeDuesPlan: {
            title: 'Beiträge',
            subtitle: 'Zahlungen buchen und Beiträge pflegen',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Die Seite zeigt eine Liste von Beiträgen: ein Jahr eines Mitgliedsbeitrags, eine Sammlung oder einen '
                + 'Teilnahmebeitrag. Oben stehen Konto, Jahr, Fälligkeit und Betrag; siehst du das Konto ein, führt sein Name '
                + 'dorthin. Darunter steht jedes Mitglied mit dem, '
                + 'was es zahlt, schon gezahlt hat, und dem offenen Betrag.',
            payTitle: 'Zahlungen und Erlass',
            payText: 'Mit dem Geldschein buchst du eine Zahlung. Der Betrag steht schon auf dem, was noch offen ist; zahlt '
                + 'jemand in Teilen, werden die Zahlungen zusammengezählt. Jede Zahlung ist eine Buchung auf dem Konto. '
                + 'Alles Weitere zu einem Beitrag steht im Menü mit den drei Punkten am Ende der Zeile. Unter „Zahlungen“ '
                + 'nimmst du dort eine Zahlung zurück, die Buchung wird dabei gelöscht.',
            waiveText: 'Im Menü erlässt du einen Beitrag, etwa für ein Ehrenmitglied; das lässt sich zurücknehmen. '
                + 'Den Grund sehen nur die Kassenwarte und das Mitglied selbst. Mit „Betrag ändern“ änderst du, was '
                + 'ein einzelnes Mitglied zahlt, nie aber auf weniger, als schon gezahlt ist.',
            invoiceText: 'Für einen offenen Beitrag stellst du im Menü eine Rechnung aus. Sie gilt als bezahlt, '
                + 'sobald der Beitrag ganz bezahlt ist; danach speicherst du sie aus demselben Menü.',
            changeTitle: 'Die Liste ändern',
            changeText: 'Änderst du den Betrag oder die abweichenden Beträge, übernehmen ihn alle Beiträge ohne Zahlung, die '
                + 'weder erlassen noch einzeln geändert sind. Änderst du nur Name, Jahr oder Fälligkeit, bleiben '
                + 'alle Beträge, wie sie sind. Neue Mitglieder kommen mit „Mitglieder hinzufügen“ dazu. Bearbeiten und Löschen '
                + 'der Liste stehen im Menü daneben. Einen Beitrag oder eine ganze Liste, auf die noch nichts gezahlt wurde, '
                + 'kannst du entfernen.',
            referenceText: 'Jeder Beitrag hat ein Kürzel wie B7K3F9Q. Es steht vorn im Verwendungszweck, den Mitglieder in der '
                + 'Übersicht der Finanzen und im Zahlcode sehen. Steht es in einer Zeile des Kontoauszugs, gehört die Zahlung zu '
                + 'diesem Beitrag, gleich wer überwiesen hat, auch als Teilbetrag. Ein vertipptes Kürzel passt zu keinem '
                + 'Beitrag; die Zeile wird dann wie bisher vorgeschlagen.',
            raiseText: 'Mit „Mitglieder dürfen mehr zahlen“ legen Mitglieder ihren Beitrag in der Übersicht der Finanzen selbst fest, '
                + 'mindestens den Betrag, den die Liste für sie vorsieht oder den die Organisation von Hand gesetzt hat. So zahlt '
                + 'etwa jemand freiwillig mehr für den Verein. Was noch fehlt, rechnet die Liste nur mit diesem '
                + 'Mindestbetrag; was jemand freiwillig mehr zahlt, ist ein Plus.',
            tip: 'Eine Zahlung lässt sich nur hier zurücknehmen, nicht auf der Seite des Kontos.',
        },
        financeReimbursements: {
            title: 'Erstattungen',
            subtitle: 'Ausgelegtes Geld an Mitglieder zurückzahlen',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier stehen die Erstattungen, die Mitglieder bei der Organisation beantragt haben: was sie '
                + 'ausgelegt haben und zurückbekommen. Jede steht beantragt, zugeordnet, freigegeben oder ausgezahlt da.',
            whoText: 'Eine neue Erstattung steht oben unter „Zu sortieren“. Sortieren dürfen alle, die die Finanzen '
                + 'einrichten oder bei einem ganzen Konto die Bücher führen: Sie ordnen die Erstattung einem Konto und '
                + 'einem seiner Töpfe zu. Danach steht sie unter „Freizugeben und auszuzahlen“ bei den Kassenwarten '
                + 'des Topfs und bei denen des ganzen Kontos. Führt dort außer dem Mitglied niemand die '
                + 'Bücher, bearbeiten sie wieder alle, die sortieren. Freigeben kann sie dann nur, wer die Bücher dieses Kontos '
                + 'führt; alle anderen ordnen sie einem anderen Konto zu oder lehnen sie ab. Wer ein Konto nur einsieht, sieht die Erstattungen '
                + 'nicht, sondern erst die Buchung nach der Auszahlung.',
            ownText: 'Eine eigene Erstattung gibt immer eine andere Person frei, zahlt sie aus oder lehnt sie ab. In der '
                + 'Liste steht bei ihr deshalb ein Hinweis statt der Knöpfe. Das gilt auch für ihren Beleg im Bereich '
                + 'Rechnungen.',
            howTo: 'So bearbeitest du sie',
            assignText: 'Mit dem Pfeil ordnest du eine beantragte Erstattung zu. Wähle das Konto und, wenn es mehrere '
                + 'hat, den Topf. Solange sie nicht freigegeben ist, ordnest du sie im Menü mit den drei Punkten neu zu '
                + 'oder schickst sie mit „Zurück zum Sortieren“ zurück.',
            eventText: 'Nennt eine Erstattung den Termin, für den das Geld ausgegeben wurde, und nutzt der Termin ein Budget, '
                + 'steht beim Zuordnen, auf welchem Konto und Topf das Budget liegt, und die Erstattung beginnt dort. Wird '
                + 'sie auf diesem Konto und Topf freigegeben, ist die Kategorie des Budgets vorgewählt.',
            forwardText: 'Führst du die Bücher eines Kontos einer Partnerorganisation, weil es deiner Organisation geteilt wird, '
                + 'steht es ebenfalls zur Wahl. Hat es dort mehrere Töpfe, wählst du auch den Topf; ist nur ein Topf geteilt, '
                + 'geht sie in diesen. Die Erstattung geht dann mit Beleg, Name und Bankverbindung des Mitglieds dorthin, '
                + 'und die Kassenwarte dort geben sie frei und zahlen sie aus. Hier steht, wie weit sie ist. Ändert das '
                + 'Mitglied sie, zieht es sie zurück oder ordnest du sie neu zu, wird sie dort zuerst zurückgeholt; nach der '
                + 'Freigabe dort geht das nicht mehr. Endet die Partnerschaft, kommt eine noch nicht freigegebene Erstattung '
                + 'zurück zum Sortieren.',
            partnerText: 'Leitet eine Partnerorganisation eine Erstattung an ein Konto weiter, das ihr geteilt wird, steht sie '
                + 'hier zugeordnet wie jede andere, auf dem Topf, den die Partnerorganisation gewählt hat. Die Bankverbindung des Mitglieds kam mit ihr und wird nach der Auszahlung '
                + 'gelöscht. Schickst du sie zurück zum Sortieren, geht sie an die Partnerorganisation zurück.',
            approveText: 'Mit dem Haken gibst du eine zugeordnete Erstattung frei. Sie wird vom zugeordneten Konto bezahlt; '
                + 'den Topf kannst du unter den Töpfen wechseln, deren Bücher du führst. Wähle die Kategorie. Passt das '
                + 'Konto nicht, schickst du sie im Menü zurück zum Sortieren. Darunter steht die Bankverbindung des Mitglieds mit einem Zahlcode für die '
                + 'Banking-App, oder ein Hinweis, dass noch keine eingetragen ist. Bankverbindungen sehen nur '
                + 'Kassenwarte, alle anderen sehen einen Hinweis darauf. Hat das Mitglied den Betrag inzwischen '
                + 'geändert, wird die Freigabe abgelehnt. Lade die Seite dann neu und prüfe den neuen Betrag.',
            payText: 'Ist das Geld überwiesen, zahlst du die Erstattung mit dem Geldschein aus. Wähle den Tag; die Zahlung '
                + 'wird auf dem Konto gebucht.',
            rejectText: 'Im Menü mit den drei Punkten lehnst du eine Erstattung ab. Gib einen Grund an, das Mitglied sieht ihn. '
                + 'Der Beleg wird dabei gelöscht. Eine Erstattung, die noch nicht zugeordnet ist, lehnt ab, wer sortiert.',
            receiptTitle: 'Der Beleg',
            receiptText: 'Der Beleg jeder Erstattung ist eine Rechnung. Im Menü mit den drei Punkten öffnest du sie über „Beleg“, '
                + 'bei einer bezahlten Erstattung über „Buchung“ auch die Buchung, die sie bezahlt hat. '
                + 'Bis zur Freigabe steht sie nicht in den Listen der Rechnungen, und auch danach wird sie nur über die '
                + 'Erstattung freigegeben oder geändert. Nimmst du bei ihr die Zahlung zurück, ist die Erstattung wieder freigegeben.',
            noticeText: 'Über eine neue Erstattung werden alle benachrichtigt, die sortieren. Ist sie zugeordnet, '
                + 'erfahren es die, bei denen sie landet. Das Mitglied erfährt, wenn sie freigegeben, ausgezahlt oder '
                + 'abgelehnt ist.',
            formerTitle: 'Ausgeschiedene Mitglieder',
            formerText: 'Scheidet ein Mitglied aus, während eine Erstattung läuft, kann sie weiter freigegeben und ausgezahlt '
                + 'werden. Die E-Mail-Adresse seines Kontos bleibt dafür an der Erstattung: Freigabe, Auszahlung und Ablehnung '
                + 'gehen per E-Mail an diese Adresse, auch wenn sie an eine Partnerorganisation weitergeleitet ist. Ist die '
                + 'Erstattung abgeschlossen, wird die Adresse gelöscht. Die Kassenwarte erfahren per Benachrichtigung, was beim '
                + 'Ausscheiden noch offen war.',
            tip: 'Prüfe vor dem Freigeben den Beleg. Betrag und Zweck sollten zur Quittung passen.',
        },
        financeFunds: {
            recordText: 'Hat das Konto mehrere Töpfe, wählst du zusätzlich den Topf. Ohne Wahl gilt der erste Topf des '
                + 'Kontos, und Zahlungen werden in diesem Topf gebucht.',
            budgetText: 'Ein Budget auf einem Konto gilt für einen seiner Töpfe und zählt nur dessen Buchungen. Hat das '
                + 'Konto mehrere Töpfe, wählst du ihn, sonst gilt der erste. Die Teile eines Budgets bleiben im selben Topf.',
            statementText: 'Hat das Konto mehrere Töpfe, wählst du für eine neue Buchung den Topf. Vorgeschlagen wird '
                + 'der Topf der letzten Buchung mit demselben Zahlungspartner.',
        },
        financeBudgets: {
            title: 'Haushaltsplan',
            subtitle: 'Was die Organisation in einem Geschäftsjahr ausgeben will und einzunehmen erwartet',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du die Budgets der Organisation für ein Geschäftsjahr: was sie für eine Kategorie ausgeben will, '
                + 'welche Einnahmen sie dafür erwartet und was die Organisation selbst trägt. Mit den Pfeilen oben wechselst du das Jahr. '
                + 'Die Seite öffnet im laufenden Geschäftsjahr.',
            whoText: 'Welche Budgets du siehst, legt die Organisation fest. Oft sind es nur die Budgets der Konten, die du '
                + 'einsehen darfst. Öffnet die Organisation den Plan für Mitglieder, siehst du ihn mit dem Recht „Haushaltsplan einsehen“.',
            howTo: 'So liest du den Plan',
            cardText: 'Jede Zeile ist ein Budget mit seiner Kategorie und seinem Konto. Ausgaben stehen rot mit Minus, '
                + 'Einnahmen grün mit Plus. Plant ein Budget beides, etwa ein Zeltlager mit Teilnehmerbeiträgen, steht daneben '
                + 'der Saldo: Einnahmen minus Ausgaben. Ein rotes Minus trägt die Kasse selbst, ein grünes Plus bleibt übrig. '
                + 'Darunter steht, wer verantwortlich ist. Die Teile, die davon abgespalten sind, folgen darunter, mit '
                + 'einem farbigen Block je Ebene davor.',
            usageText: 'Unter Stand zeigt je ein Balken, wie viel schon ausgegeben und eingenommen ist, gemessen am Plan. '
                + 'Ist mehr ausgegeben als geplant, wird der Balken rot. Jede Buchung zählt bei dem genauesten Budget ihres '
                + 'Geschäftsjahres, das zu ihrer Kategorie und ihrem Konto passt. Ein Budget zeigt dazu alles, was bei seinen '
                + 'Teilen gebucht ist, so siehst du am obersten Budget, wie weit der ganze Plan ist.',
            orderedText: 'Unter dem Balken steht, was Beschaffungen gegen das Budget bestellt haben und noch nicht bezahlt ist: '
                + 'der Preis einer bestellten Beschaffung ohne Rechnung, und sobald eine Rechnung verknüpft ist, der noch offene '
                + 'Teil dieser Rechnung. Was schon bezahlt ist, steht als Buchung unter ausgegeben, so zählt nichts doppelt. '
                + 'Was übrig bleibt, rechnet das Bestellte mit ein. Vom Bestellten zum Ausgegebenen wechselt ein Betrag nur, '
                + 'wenn die Zahlung auf Kategorie, Konto und Geschäftsjahr des Budgets gebucht wird. Eine Beschaffung, die ohne '
                + 'Rechnung geliefert wurde, bleibt bestellt, bis eine Rechnung verknüpft ist.',
            usageIncomeText: 'Bei einer Kategorie für beide Richtungen zählt Geld, das hinausgeht, als Ausgabe und Geld, das '
                + 'hereinkommt, als Einnahme. Bei einer Kategorie für nur eine Richtung wird verrechnet: Eine Erstattung senkt '
                + 'die Ausgaben, eine Rückzahlung die Einnahmen. Die Buchungen selbst siehst du nur bei den Konten, die du '
                + 'einsehen darfst.',
            usageHiddenText: 'Den Stand siehst du nur mit Zugang zu dem Geld dahinter: bei einem Budget für ein Konto, wenn '
                + 'du dieses Konto oder seinen Topf einsehen darfst, und immer nur, wenn du jedes Konto oder jeden Topf '
                + 'einsehen darfst, auf dem für das Budget oder seine Teile gebucht wurde. Sonst steht beim Budget nur der '
                + 'Plan. Öffnet die Organisation den Plan für Mitglieder, sieht den Stand jeder mit dem Recht „Haushaltsplan einsehen“.',
            totalsText: 'Am Ende der Tabelle stehen die Summen des Jahres: Ausgaben, Einnahmen und der Saldo. Teile zählen '
                + 'nicht mit, weil sie schon im Budget darüber stecken.',
            deviationTitle: 'Soll und Ist vergleichen',
            deviationText: 'Mit dem Umschalter oben wechselst du von Plan zu Soll-Ist. Dort steht je Budget, was geplant war '
                + '(Soll), was tatsächlich ausgegeben oder eingenommen wurde (Ist) und die Abweichung. Grün heißt besser als '
                + 'geplant, also weniger ausgegeben oder mehr eingenommen, rot heißt schlechter. So siehst du auf einen Blick, '
                + 'wo zum Beispiel mehr Spenden eingegangen sind oder Ausgaben über ihr Budget gingen.',
            ownersTitle: 'Wenn du für ein Budget verantwortlich bist',
            ownersText: 'Bist du für ein Budget verantwortlich, steht es oben unter „Meine Budgets“, mit allem '
                + 'darunter. Dort spaltest du Teile ab, änderst oder löschst sie und wählst, wer für einen Teil '
                + 'verantwortlich ist.',
            ownersLimitText: 'Das Budget selbst änderst du nicht. Deine Teile dürfen zusammen nie mehr Ausgaben oder '
                + 'Einnahmen planen als das Budget.',
            eventTitle: 'Budgets von Terminen',
            eventText: 'Wer Termine bearbeitet, wählt auf der Seite eines Termins oder einer Terminreihe unter „Budget“ ein Budget '
                + 'aus dem Geschäftsjahr, in dem der Termin stattfindet. Zur Wahl stehen die Budgets, die er einsieht oder '
                + 'verantwortet. Die Seite zeigt dann Plan und Stand, soweit der Haushaltsplan sie dem Leser zeigt.',
            eventCategoryText: 'Damit der Stand nur den Termin zeigt, bekommt sein Budget am besten eine eigene Unterkategorie. '
                + 'Teilt ein Budget seine Kategorie mit einem anderen des Jahres, weist die Auswahl darauf hin. '
                + 'Teilnahmebeiträge des Termins beginnen auf Konto, Topf und Kategorie des Budgets.',
            managersTitle: 'Für die Finanzverwaltung',
            managersText: 'Mit „Budget anlegen“ planst du ein Budget für das gezeigte Jahr: die Kategorie, das Konto oder die '
                + 'ganze Organisation, die Ausgaben und die Einnahmen, die sie gegenfinanzieren. Welche Seite du ausfüllen kannst, '
                + 'hängt von der Kategorie ab. Beim Tippen siehst du gleich den Saldo.',
            partsText: 'Mit dem Verzweigungssymbol spaltest du einen Teil ab. Ein Teil gehört zum Jahr seines Budgets und nimmt '
                + 'dessen Kategorie oder eine darunter. Seine Ausgaben und Einnahmen kommen aus dem Budget darüber. Planen die '
                + 'Teile mehr als das Budget, steht das rot unter dem Balken.',
            copyText: 'Hat ein Jahr noch keine Budgets, übernimmst du mit „Plan aus … übernehmen“ die Budgets des Vorjahres '
                + 'mit ihren Teilen, Beträgen und Verantwortlichen. Danach passt du sie an. Budgets auf archivierten Kategorien '
                + 'oder Konten bleiben zurück.',
            ownersManagedText: 'Unter „Verantwortlich“ wählst du, wer sich um ein Budget kümmert, zum Beispiel der Vorstand '
                + 'für die Ausrüstung. Verantwortliche sehen das Budget mit allem darunter, spalten Teile ab und verteilen das '
                + 'Geld darin. Das Budget selbst ändern sie nicht.',
            giveText: 'Unter „An Partnerorganisationen geben“ gibst du ein Budget einer Partnerorganisation weiter. Wer dort verantwortlich '
                + 'ist, spaltet Teile davon ab.',
            deleteText: 'Mit dem Papierkorb löschst du ein Budget mit allen Teilen, die davon abgespalten sind. Vorher '
                + 'erscheint eine Rückfrage.',
            exampleTitle: 'So sieht der Plan aus',
            tip: 'Ein Budget ist kein Kontostand. Es zeigt, was für ein Jahr geplant ist und wie viel davon schon '
                + 'ausgegeben oder eingenommen ist, nicht wie viel auf einem Konto liegt.',
            partnersTitle: 'Budgets von Partnerorganisationen',
            partnersText: 'Teilt eine Partnerorganisation ein Konto mit euch, stehen ihre Budgets des Jahres an diesem Konto unter einer '
                + 'eigenen Überschrift. Es gelten dieselben Regeln wie bei euren Budgets: Wer das Konto einsieht, sieht sie.',
            givenText: 'Eine Partnerorganisation kann euch auch ein Budget geben. Wer bei euch dafür verantwortlich ist, legst du '
                + 'in der Einrichtung im Reiter Partnerorganisationen fest. Die Verantwortlichen spalten dort Teile ab, wie bei '
                + 'einem eigenen Budget, und bleiben dabei im Rahmen des Budgets.',
        },
        documentsOverview: {
            title: 'Dokumente',
            subtitle: 'Deine Dokumente, die Ablage der Wache und die Vorlagen',
            whatIs: 'Was du hier findest',
            whatIsText: 'Unter Meine Dokumente siehst du deine eigenen Dokumente. Bist du für Kinder '
                + 'verantwortlich, stehen ihre Dokumente darunter, jeweils mit ihrem Namen.',
            createTitle: 'Selbst ein Dokument erstellen',
            createText: 'Unter jeder Liste steht „Dokument erstellen" mit den Vorlagen, die die Wache dafür '
                + 'freigegeben hat. Ein Klick erstellt das PDF und legt es gleich in die Liste. Fehlen Angaben in '
                + 'deinem Profil, zeigt Ember dir, welche.',
            profileText: 'Im Profil siehst du deine Dokumente weiterhin. Erstellt werden sie hier.',
            exampleTitle: 'So sieht ein Angebot aus',
            exampleOffer: 'Teilnahmebescheinigung',
            pagesTitle: 'Die Seiten im Bereich Dokumente',
            pageOwn: 'Deine Dokumente und die deiner Kinder, mit allem, was du selbst erstellen kannst.',
            pageStore: 'Die gesamte Ablage der Wache, mit Suche und Filtern.',
            pageTemplates: 'Briefe und PDF-Formulare, aus denen Dokumente für Mitglieder entstehen.',
            pageGenerated: 'Wer welches Dokument aus welcher Vorlage bekommen hat.',
            pageFonts: 'Eigene Schriften für die Vorlagen.',
            tip: 'Die Ablage, die Vorlagen und die Liste der erstellten Dokumente siehst du nur mit den passenden '
                + 'Rechten. Deine eigenen Dokumente siehst du immer.',
        },
        generatedDocuments: {
            title: 'Erstellte Dokumente',
            subtitle: 'Wer welches Dokument aus welcher Vorlage bekommen hat',
            whatIs: 'Was die Liste zeigt',
            whatIsText: 'Jedes Dokument, das aus einer Vorlage erstellt wurde, steht hier: für wen, aus welcher '
                + 'Vorlage und aus welcher Fassung, von wem und wann. Auch Vorlagen des Verbands sind dabei.',
            versionText: 'Ändert jemand eine Vorlage, bleiben fertige Dokumente, wie sie sind. An der Version '
                + 'siehst du, welche Fassung ein Mitglied hat.',
            howTo: 'Suchen und filtern',
            howToText: 'Sortiere über die Spaltenköpfe und filtere zum Beispiel nach einer Vorlage oder nach '
                + 'selbst erstellten Dokumenten. Über das Spalten-Symbol blendest du Spalten ein und aus.',
            goneText: 'Ist ein Mitglied gelöscht, steht dort „Nicht mehr da". „In den Dokumenten" zeigt, ob das '
                + 'Dokument noch abgelegt ist.',
            pagesText: 'Die Liste zeigt zuerst die 500 neuesten Dokumente. Mit „Ältere laden" kommen die nächsten '
                + 'dazu; Suche und Filter wirken auf alles, was geladen ist.',
            rightsText: 'Die Liste sieht, wer „Mitgliederdokumente einsehen" hat.',
            signatureTitle: 'Unterschriften',
            signatureText: 'Die Spalte „Unterschriften" zeigt, wie es um ein Dokument steht: unterschrieben, '
                + 'teilweise unterschrieben mit der Zahl der Unterschriften, offen, zurückgezogen, ersetzt oder '
                + 'nicht angefordert. Du kannst auch danach filtern.',
            signatureNobodyText: '„Niemand kann unterschreiben" heißt, dass ein Feld auf niemanden wartet, der es '
                + 'unterschreiben kann. Das passiert zum Beispiel, wenn es keine zweite erziehungsberechtigte '
                + 'Person gibt oder die Vorlage keine ausstellende Person nennt.',
            manageTitle: 'Unterschriften verwalten',
            manageText: 'Ein Klick auf eine Zeile öffnet die Anfrage. Du siehst jedes Feld mit der Person, die '
                + 'unterschreiben soll, ihrer Erklärung und wann und womit unterschrieben wurde. „Aktuelle Fassung '
                + 'herunterladen" speichert das Dokument, wie es jetzt ist.',
            manageSettleText: 'Ein offenes Feld bestätigst du als „Auf Papier unterschrieben", lässt es mit '
                + '„Erlassen" ohne Unterschrift gelten oder bittest mit „Zurückziehen" nicht mehr darum. Ember '
                + 'fragt vorher noch einmal nach. Die nächste versiegelte Fassung zeigt es nach wenigen Minuten.',
            manageWithdrawText: '„Ganze Anfrage zurückziehen" bittet um keine offene Unterschrift mehr. Was schon '
                + 'unterschrieben ist, bleibt. Danach kannst du für das Dokument wieder um Unterschriften bitten.',
            manageCorrectionText: 'Hast du das Dokument nach einer Änderung neu erstellt, wähle es unter „Nach einer '
                + 'Änderung neu anfragen". Die alte Anfrage wird ersetzt, ihre Unterschriften bleiben erhalten.',
            exampleStatement: 'Ich bin erziehungsberechtigt und stimme der Teilnahme zu.',
            tip: 'Willst du ein Dokument erneut erstellen, öffne die Seite des Mitglieds und wähle „Dokument '
                + 'erstellen".',
        },
        membersTags: {
            rulesTitle: 'Mitglieder nach Regel',
            rulesText: 'Ein Tag kann seine Mitglieder wie eine Gruppe aus einer Regel nehmen, etwa alle, deren '
                + 'JuLeiCa in den nächsten zehn Monaten abläuft. Wie Regeln aufgebaut sind, steht bei den Gruppen. '
                + 'Eine Regel kann nicht nach einem privaten Tag fragen, und ein Tag, nach dem eine Regel fragt, '
                + 'kann nicht privat werden. Ein privater Tag kann seine Mitglieder aber selbst aus einer Regel nehmen.',
            title: 'Tags',
            subtitle: 'Mitglieder mit Tags markieren.',
            whatIs: 'Was sind Tags?',
            whatIsText: 'Tags sind wie kleine Aufkleber, die du Mitgliedern zuweisen kannst. Sie dienen der schnellen Markierung - zum Beispiel „Ersthelfer", „Fahrer" oder „Schwimmabzeichen".',
            differenceTitle: 'Unterschied zu Gruppen',
            differenceText: 'Tags haben keine Rechte und beeinflussen keine Anwesenheit oder Sichtbarkeit. Sie sind rein informativ - wie ein Notizzettel am Profil.',
            exampleTitle: 'So sieht die Tag-Verwaltung aus',
            colorTitle: 'Tag-Farbe',
            colorText: 'Tags können eine eigene Farbe haben. Die Farbe wird als kleiner Punkt neben dem Tag-Namen angezeigt.',
            visibilityTitle: 'Sichtbarkeit',
            visibilityText: 'Tags können als sichtbar markiert werden. Sichtbare Tags werden auch den Mitgliedern selbst angezeigt. Unsichtbare Tags sehen nur Verwalter.',
            convertTitle: 'Tag zu Gruppe umwandeln',
            convertText: 'Du kannst einen Tag in eine Gruppe umwandeln. Die Mitglieder bleiben erhalten und die Gruppe kann dann auch Berechtigungen erhalten.',
            tip: 'Tags sind optional. Wenn du keine brauchst, kannst du diese Seite ignorieren.',
        },
        membersChanges: {
            title: 'Änderungen',
            subtitle: 'Profiländerungen prüfen und bestätigen.',
            whatIs: 'Was sind Änderungen?',
            whatIsText: 'Wenn ein Mitglied ein Profilfeld ändert, das mit „Bei Änderung benachrichtigen" markiert ist, erscheint die Änderung hier. So kannst du prüfen, ob alles korrekt ist.',
            confirmTitle: 'Änderungen bestätigen',
            confirmText: 'Du siehst den alten und den neuen Wert. Klicke auf Prüfen, um zum Profil des Mitglieds zu navigieren und die Änderung dort zu bestätigen.',
            badgeTitle: 'Badge in der Seitenleiste',
            tabsTitle: 'Ausstehend & Verlauf',
            tabsText: 'Ausstehend zeigt unbestätigte Änderungen. Verlauf zeigt alle bisherigen Änderungen.',
            exampleTitle: 'So sieht eine Änderung aus',
            historyTitle: 'Verlauf',
            historyText: 'Im Verlauf-Tab siehst du alle früheren Änderungen.',
            badgeText: 'Die rote Zahl neben „Änderungen" in der Seitenleiste zeigt an, wie viele unbestätigte Änderungen es gibt.',
            tip: 'Bestätige Änderungen zeitnah, damit die Daten immer aktuell sind.',
            namesTitle: 'Gewünschte Namen',
            namesText: 'Ändert ein Mitglied seinen eigenen Namen, gilt der neue Name erst, wenn du ihn bestätigst. Solche Wünsche stehen oben unter „Gewünschte Namen". Mit Bestätigen bekommt das Mitglied den neuen Namen. Mit Ablehnen bleibt der alte Name, und du kannst eine Begründung dazuschreiben. Das Mitglied bekommt in beiden Fällen eine Benachrichtigung. Gehört das Mitglied zu mehreren Wachen, reicht die Entscheidung einer Wache.',
        },
        membersFormer: {
            title: 'Ehemalige Mitglieder',
            subtitle: 'Ehemalige Mitglieder einsehen und reaktivieren.',
            whatIs: 'Was sind ehemalige Mitglieder?',
            whatIsText: 'Wenn jemand die Wache verlässt, wird das Mitglied als ehemalig markiert. Die Person kann sich dann nicht mehr anmelden und wird aus allen Gruppen entfernt. Die Profildaten bleiben aber erhalten.',
            markTitle: 'Mitglied als ehemalig markieren',
            markText: 'Das machst du auf der Detailseite des Mitglieds. Bevor du das tun kannst, müssen alle zugewiesenen Gegenstände zurückgegeben sein. '
                + 'Der Dialog zeigt außerdem, was in den Finanzen noch offen ist: offene Posten, laufende Erstattungen und Konten, '
                + 'für die das Mitglied als einziger Kassenwart eingetragen ist. Das hält das Ausscheiden nicht auf; die Kassenwarte '
                + 'werden danach benachrichtigt.',
            reactivateTitle: 'Reaktivieren',
            reactivateText: 'Hier kannst du ehemalige Mitglieder wieder reaktivieren. Sie erhalten dann wieder die Basisrollen und können sich erneut anmelden.',
            exampleTitle: 'So sieht die Liste aus',
            tip: 'Ehemalige Mitglieder werden nicht gelöscht - ihre Daten bleiben für die Dokumentation erhalten.',
        },
        inventoryDamaged: {
            title: 'Beschädigte Ausrüstung',
            subtitle: 'Kaputte Stücke melden, auflisten und wieder freigeben.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier stehen alle Stücke eurer Wache, die als beschädigt gemeldet sind. Du siehst, was kaputt ist, seit wann und wer es gemeldet hat. Ein Klick auf ein Stück öffnet seine Seite.',
            leftOutText: 'Ein beschädigtes Stück wird nicht ausgegeben und nicht an Partnerwachen verliehen. In der Liste der freien Stücke fehlt es, bis es repariert ist.',
            howTo: 'Wie melde ich ein Stück als beschädigt?',
            markText: 'Öffne die Seite des Stücks. Unter „Zustand“ klickst du auf „Als beschädigt melden“ und schreibst kurz dazu, was kaputt ist. Das dürfen alle, die das Inventar bearbeiten oder Inventurprüfungen machen.',
            notifyText: 'Sobald ein Stück als beschädigt markiert ist, bekommen alle eine Benachrichtigung, die das Inventar bearbeiten oder prüfen dürfen. Wer es selbst markiert hat, bekommt keine.',
            swapText: 'Hat ein Mitglied ein Stück aus einem Inventar gleicher Stücke, etwa eine Jacke, wird beim Melden ein Tausch in derselben Größe gestartet, wenn eure Wache Bewegungen nutzt. So bekommt das Mitglied schnell ein heiles Stück. Läuft der Tausch, legt er fest, was mit dem kaputten Stück geschieht.',
            emptyText: 'Ist nichts beschädigt, steht dort: „{empty}“',
            repairText: 'Ist das Stück wieder heil, klickst du auf „Repariert“. Lässt es sich nicht mehr reparieren, klickst du auf „Nicht mehr zu reparieren“. Dann gilt es als verloren, wie ein verschwundenes Stück.',
            procureText: 'Nutzt eure Wache die Beschaffung, bestellst du mit „Nachbeschaffen“ gleich einen Ersatz. Die Zeile zeigt danach „Ersatz geplant“ oder „Ersatz bestellt“, ein Klick darauf öffnet die Beschaffung. Ist der Ersatz da, wird das beschädigte Stück als ersetzt ausgebucht und bleibt im Verlustbuch. Gehört das Stück zu einem laufenden Vorgang, etwa dem Tausch, den die Meldung gestartet hat, steht das an der Zeile und führt zum Vorgang. „Nachbeschaffen“ fehlt dann, bis der Vorgang vorbei ist.',
            exampleTitle: 'So sieht die Liste aus',
            tip: 'Die Notiz kannst du jederzeit mit „Notiz ändern“ ergänzen, zum Beispiel wenn die Reparatur bestellt ist.',
            sampleJacket: 'Einsatzjacke Gr. 52',
            sampleClothing: 'Schutzkleidung',
            sampleJacketNote: 'Reißverschluss gerissen',
            sampleRadio: 'Handfunkgerät HRT 7',
            sampleRadios: 'Funk',
            sampleRadioNote: 'Akku lädt nicht mehr',
        },
        inventoryLost: {
            title: 'Verlorene Ausrüstung',
            subtitle: 'Alles, was als verloren gemeldet ist, an einer Stelle.',
            whatIs: 'Was ist das?',
            whatIsText: 'Unter Inventar → Organisation → Verloren stehen alle Stücke eurer Wache, die als verloren gemeldet sind. Du siehst, was es ist, aus welchem Inventar, wer es zuletzt hatte und seit wann es fehlt. Die Stücke, die am längsten fehlen, stehen oben.',
            howText: 'Ein Stück gilt als verloren, wenn es auf seiner Seite als verloren gemeldet wird oder eine Inventurprüfung es nicht findet. Auch ein Stück, das sich nicht mehr reparieren lässt, landet hier.',
            notifyText: 'Sobald ein Stück als verloren markiert ist, bekommen alle eine Benachrichtigung, die das Inventar bearbeiten dürfen. Wer es selbst markiert hat, bekommt keine.',
            exampleTitle: 'So sieht die Liste aus',
            actionsTitle: 'Ersetzt oder wiedergefunden',
            replacedText: 'Mit „Ersetzt“ buchst du ein Stück aus, für das es Ersatz gibt. Es verschwindet aus dem Inventar und aus allen Zählungen und bleibt im Verlustbuch. Auf der Seite des Mitglieds steht unter „Ersetzte Verluste“, was es schon verloren hat. Der Ersatz ist immer ein neues Stück mit eigener Kennung.',
            foundText: 'Taucht das alte Stück doch wieder auf, klickst du auf „Wiedergefunden“. Dann liegt es wieder bei dem, der es zuletzt hatte, oder im Lager.',
            procureText: 'Nutzt eure Wache die Beschaffung, bestellst du mit „Nachbeschaffen“ gleich den Ersatz. Inventar, Größe, Mitglied und eine Notiz sind schon ausgefüllt. Die Zeile zeigt danach „Ersatz geplant“ oder „Ersatz bestellt“, ein Klick darauf öffnet die Beschaffung. Ist der Ersatz da, wird das alte Stück von selbst als ersetzt ausgebucht. Das geht nur bei Inventaren gleicher Stücke.',
            tip: 'Beides dürfen alle, die das Inventar bearbeiten. Auf der Seite eines verlorenen Stücks stehen dieselben Knöpfe als „Als gefunden melden“ und „Als ersetzt ausbuchen“.',
        },
        inventoryOverview: {
            title: 'Inventarübersicht',
            subtitle: 'Alles Wichtige zum Inventar auf einen Blick.',
            whatShown: 'Was zeigt die Übersicht?',
            whatShownText: 'Die Inventarübersicht ist wie ein Statusbericht für deine gesamte Ausrüstung. Hier siehst du:',
            openExchanges: 'Offene Tausch-Anfragen - Anfragen von Mitgliedern, die Ausrüstung tauschen möchten.',
            openProcurement: 'Offene Beschaffungen - Ausrüstung, die noch bestellt oder besorgt werden muss.',
            requestPanel: 'Material anfragen - hier bittest du den Träger um ein Teil. Führt er sein Material in '
                + 'Ember, geht die Anfrage als Vorgang an ihn. Sonst notierst du sie als Beschaffung.',
            tip: 'Diese Seite ist nur für Inventarverwalter sichtbar.',
        },
        inventoryMy: {
            title: 'Mein Inventar',
            subtitle: 'Deine zugewiesene Ausrüstung einsehen.',
            whatIs: 'Was ist mein Inventar?',
            whatIsText: 'Hier siehst du alle Ausrüstungsgegenstände, die dir zugewiesen sind - zum Beispiel Helm, Jacke oder Stiefel. Jeder Gegenstand hat einen Namen und eventuell eine Größe und eine Kennung.',
            exchangeTitle: 'Tausch anfragen',
            exchangeText: 'Wenn ein Gegenstand nicht mehr passt oder kaputt ist, kannst du einen Tausch anfragen. Klicke auf den Button beim Gegenstand und wähle den Grund: zu klein, zu groß, kaputt oder ein anderer Grund in eigenen Worten. Die gewünschte Größe ist danach schon vorgewählt, eine Größe größer, kleiner oder gleich, und steht neben deiner aktuellen Größe. Du kannst sie ändern und eine Anmerkung dazuschreiben.',
            runningTitle: 'Laufende Vorgänge',
            runningText: 'Deine Liste zeigt, was du gerade hast. Läuft für ein Teil ein Vorgang, steht daran der letzte erledigte Schritt und auf wen gerade gewartet wird, genau wie unter den laufenden Vorgängen. Sobald du ein Teil an der Wache abgibst, verschwindet es aus deiner Liste und steht nur noch unter den laufenden Vorgängen. Der Ersatz erscheint in deiner Liste, wenn er dir übergeben wird. Die Zahl neben dem Inventar zählt wie die Wache: Ein Teil, das du für einen laufenden Tausch abgegeben hast, zählt noch mit. Was ein Vorgang dir bald bringt, steht als Karte „Kommt“ im passenden Inventar.',
            withdrawTitle: 'Tausch zurücknehmen',
            withdrawText: 'Solange du das Teil noch hast, kannst du deine Anfrage bei den laufenden Vorgängen selbst zurücknehmen. Danach entscheidet die Wache darüber, denn ab der Abgabe liegt das Teil bei ihr.',
            lostTitle: 'Als vermisst melden',
            lostText: 'Findest du einen Gegenstand nicht mehr, meldest du ihn selbst als vermisst. Er gilt ab diesem Moment als vermisst und bleibt dir zugeordnet, bis er ersetzt wird. In der Zählung neben dem Inventar zählt er aber nicht mehr mit, und einen Tausch kannst du für ihn nicht mehr anfragen. Betreust du jemanden, kannst du die Meldung auch für diese Person abgeben.',
            lostNoteText: 'Manche Wachen verlangen dabei eine kurze Notiz, was passiert ist. Steht sie im Formular als Pflichtfeld, kommt die Meldung ohne sie nicht durch.',
            lostReplacementText: 'Ein Ersatz kommt damit nicht automatisch. Ob welcher angefordert wird, entscheidet die Wache in einem zweiten Schritt.',
            tip: 'Taucht ein vermisster Gegenstand wieder auf, kann die Wache die Meldung zurücknehmen.',
        },
        inventorySelfCheck: {
            title: 'Eigene Ausrüstung prüfen',
            subtitle: 'Von zu Hause aus sagen, was du noch hast.',
            whatIs: 'Worum es geht',
            whatIsText: 'Die Wache muss wissen, ob deine Ausrüstung noch da ist und noch passt. Dafür musst du nicht mehr in die Wache kommen: Du bekommst eine Aufgabe, gehst deine Sachen durch und sagst zu jedem Stück, wie es aussieht.',
            whereText: 'Die Aufgabe steht auf deiner Startseite und in deiner Liste offener Aufgaben. Sie hält dich nirgends auf: Du kannst sie liegen lassen und dich normal weiter durch Ember bewegen.',
            answersTitle: 'Was du sagen kannst',
            answersHaveIt: 'Habe ich - der Normalfall.',
            answersWrongRecord: 'Das ist nicht das, was ich habe - die Wache hat etwas anderes notiert als du tatsächlich hast. Was du wirklich hast, trägst du nicht selbst ein; das macht jemand von der Wache.',
            answersWrongSize: 'Stimmt nur die Größe nicht, stell sie direkt am Stück um: Steht 128 da und du hast ein 134, wählst du 134 aus. Damit ist gesagt, dass die Erfassung nicht stimmt, und die Wache sieht die richtige Größe als Angabe statt als Satz, den jemand lesen muss.',
            answersLost: 'Finde ich nicht mehr - das gilt sofort. Es ist keine Anfrage, und niemand muss sie beantworten. Taucht das Stück wieder auf, kann die Wache das zurücknehmen.',
            answersExchange: 'Tauschen - der Tausch geht sofort an die Wache und wartet auf niemanden. Du wählst den Grund: zu klein, zu groß, kaputt oder ein anderer Grund in eigenen Worten. Zu klein und zu groß stellen die gewünschte Größe eine Größe weiter, kaputt lässt sie gleich. Neben der gewünschten steht deine aktuelle Größe, und du kannst die Vorauswahl jederzeit ändern.',
            answersNeverHad: 'Hatte ich nie - für einen Platz, für den du nie etwas bekommen hast.',
            answersHaveOne: 'Ich habe eins - du hast etwas, das niemand notiert hat. Steht eine Nummer darauf, kannst du sie eintippen; du musst aber nicht. Gibt es das Stück in Größen, kannst du die Größe dazusagen. Auch das ist freiwillig: Weißt du sie nicht, kommst du trotzdem durch, und die Wache sieht, dass keine genannt wurde.',
            answersBorrowedText: 'Bei Material einer Partnerwache kannst du nur sagen, ob du es hast. Ein Verlust gehört dort auf die Ausleihe, über die es zu euch gekommen ist.',
            answersOnMovementText: 'Läuft für ein Stück schon ein Vorgang, etwa ein Tausch, kannst du es hier weder als vermisst melden noch tauschen. Was damit passiert, regelt die Wache in diesem Vorgang.',
            saveTitle: 'Zwischendurch aufhören',
            saveText: 'Mit „Zwischenspeichern" wird festgehalten, was du bisher gesagt hast. Du kannst die Stiefel anziehen gehen und später weitermachen. Erst mit „Abgeben" geht die Aufgabe zur Wache.',
            afterTitle: 'Nach dem Abgeben',
            afterText: 'Die Wache sieht sich deine Angaben an. Eine Angabe, die sich nicht klären lässt, kommt mit einer Begründung zurück; dann steht die Aufgabe wieder offen und du siehst genau diese eine Angabe erneut. Alles Übrige wird nicht noch einmal gefragt.',
            guardianTitle: 'Für ein Kind antworten',
            guardianText: 'Betreust du jemanden, steht dessen Aufgabe neben deiner eigenen und trägt den Namen der Person. Du beantwortest sie genau so. Festgehalten wird, dass du geantwortet hast.',
            tip: 'Prüft jemand von der Wache deine Sachen selbst, während deine Aufgabe offen ist, ersetzt diese Prüfung deine Aufgabe. Was du gesagt hast, bleibt sichtbar.',
        },
        inventorySelfCheckReview: {
            title: 'Selbstauskunft prüfen',
            subtitle: 'Angabe für Angabe entscheiden, was daraus folgt.',
            whatIs: 'Worum es geht',
            whatIsText: 'Eine Selbstauskunft wird nicht angezweifelt, sondern zugeordnet. Die Frage lautet nicht „stimmt das", sondern „auf welchen Eintrag zielt das, und was folgt daraus". Diese Frage kannst du aus den Unterlagen der Wache beantworten, ohne die Stiefel gesehen zu haben.',
            perRowTitle: 'Eine Angabe nach der anderen',
            perRowText: 'Jede Angabe steht für sich: übernehmen, richtigstellen oder zurückgeben. Unter jeder Angabe steht, was das Übernehmen bewirken würde.',
            correctTitle: 'Richtigstellen ist der Normalfall',
            correctText: 'Sagt jemand, die Jacke sei weg, und die Wache hat die falsche Jacke notiert, ist die Aussage richtig und der Eintrag falsch. Dann stellst du den Eintrag richtig und übernimmst die Angabe. Zurückgeben würde von der Person verlangen, ein Problem zu lösen, das nur die Wache sehen kann.',
            correctFateText: 'Vor dem Übernehmen steht, was mit dem bisher erfassten Stück passiert: zurück ins Lager, zurück an den Verband, oder gelöscht, wenn es kein Lager gibt, in das es zurück könnte.',
            refuseTitle: 'Zurückgeben',
            refuseText: 'Nur für Angaben, die sich gar nicht klären lassen, etwa wenn jemand ein Stück nennt, das einer anderen Person gehört. Die Aufgabe geht mit genau dieser einen Angabe zurück; übernommene Angaben werden nicht erneut gefragt.',
            identifierTitle: 'Eingetippte Nummern',
            identifierText: 'Eine Nummer, die jemand von einem Stück abgelesen hat, wird nur gesucht, nie geglaubt. Du siehst alle Treffer: ein freies Stück, ein Stück bei jemand anderem, mehrere Treffer, gar keinen, oder die Nummer eines Behälters. Was daraus wird, entscheidest du.',
            approvalTitle: 'Wer nicht freigeben darf',
            approvalText: 'Die eigene Auskunft darf niemand freigeben, auch mit der Berechtigung nicht, und wer für ein Kind geantwortet hat, gibt diese Auskunft nicht selbst frei. Auf der Prüfung stehen zwei Namen, und das sind nur dann zwei, wenn es zwei Personen sind.',
            resultTitle: 'Was am Ende steht',
            resultText: 'Ist die letzte Angabe übernommen, entsteht eine echte Prüfung mit denselben Wirkungen wie eine vor Ort: sie zählt als letzte Prüfung, steht im Verlauf jedes Stücks und trägt beide Namen, den der auskunftgebenden und den der freigebenden Person.',
            tip: 'Du kannst jederzeit selbst zur Prüfung vor Ort ansetzen. Damit wird eine offene Selbstauskunft ersetzt und nichts davon übernommen.',
        },
        inventoryFlows: {
            title: 'Abläufe',
            subtitle: 'Welche Schritte ein Vorgang von Ausrüstung geht, und wer sie bestätigt.',
            whatIs: 'Was ein Ablauf ist',
            whatIsText: 'Ein Ablauf ist die Kette von Schritten, die ein Vorgang geht. Jeder Schritt legt fest, wer ihn bestätigt, um welches Teil es geht und wo das Teil danach liegt.',
            shapeText: 'Jede Kette beginnt mit einer Anforderung und endet damit, dass die Stelle, bei der das Teil landet, den Erhalt bestätigt. Kürzer als zwei Schritte geht es deshalb nicht, und eine Kette, die unterwegs endet oder nicht festlegt, welches Teil angekommen ist, wird beim Speichern abgelehnt.',
            whichApplies: 'Welcher Ablauf gilt',
            groupedText: 'Die Ketten stehen nach Zweck gruppiert untereinander. Zugeklappt zeigt jede Karte nur, aus wie vielen Schritten die Kette besteht; der Pfeil klappt die Zeichnung und die Schritte auf.',
            whichAppliesText: 'Drei Dinge entscheiden das: wofür der Vorgang läuft, wem das Teil gehört, und ob am anderen Ende das Lager der Wache oder ein Mitglied steht. Für jede dieser Kombinationen gibt es genau eine Kette, und welche Kombination eine Kette bedient, steht oben auf ihrer Karte.',
            ownerText: 'Gehört das Teil dem Träger und führt der Träger sein Lager hier, gelten seine Ketten. Führt er es nicht hier, geht die Wache seine Schritte an seiner Stelle, und im Verlauf steht, dass sie behauptet und nicht bestätigt wurden. Anfragen an einen solchen Träger gibt es nicht, deshalb fehlen die Ketten für Anfragen dann in der Liste.',
            editing: 'Schritte ändern',
            editingText: 'Ein Schritt lässt sich umbenennen und in allen Angaben ändern, solange gerade kein Vorgang auf dieser Kette unterwegs ist. Ein Schritt, der nicht mehr gebraucht wird, wird stillgelegt statt gelöscht, damit abgeschlossene Vorgänge weiter so lesbar bleiben, wie sie gegangen wurden.',
            orderText: 'Die Reihenfolge lässt sich mit den Pfeilen ändern. Ein vergessener Schritt muss also nicht ans Ende, sondern kann dorthin, wo er hingehört.',
            receiptTitle: 'Erhalt ohne Bestätigung des Mitglieds',
            receiptText: 'Hat eine Kette einen Schritt, in dem das Mitglied den Erhalt eines Teils bestätigt, zeigt ihre Karte dafür einen Schalter. Ist er an, wartet die Kette nicht auf das Mitglied: der Schritt wird in seinem Namen bestätigt, sobald ein Vorgang ihn erreicht, und im Verlauf steht „automatisch bestätigt". Das Mitglied bekommt keine Bitte um Bestätigung. Andere Ketten fragen weiter nach.',
            receiptWaitingText: 'Vorgänge, die beim Einschalten schon auf diesen Schritt warten, bleiben stehen und werden wie bisher bestätigt oder erzwungen.',
            restoreTitle: 'Eine Kette zurücksetzen',
            restoreText: 'Zu jeder Kombination gehört eine vorbereitete Kette. Der Pfeil auf der Karte setzt die Kette darauf zurück, nachdem du die Rückfrage bestätigt hast: die Schritte werden ersetzt, die Kombination bleibt.',
            restoreMovingText: 'Sind auf der Kette noch Vorgänge unterwegs, nennt die Rückfrage jeden einzeln: den Schritt, auf dem er jetzt steht, und den Schritt der neuen Kette, auf dem er weitergeht. Wo sich der nicht sicher zuordnen ließ, ist der Vorgang markiert und du wählst den Schritt selbst. Zurückgesetzt wird erst, wenn für jeden Vorgang einer feststeht.',
            restoreOwnerText: 'Eine Kette, die der Träger vorgibt, lässt sich hier nicht zurücksetzen: sie gehört ihm und nicht der Wache. Eine Kette, die die Wache selbst geschrieben hat, steht für keine Kombination und hat deshalb auch keine Vorgabe, auf die sie zurückgehen könnte.',
            problemsTitle: 'Wenn eine Kette nicht stimmt',
            problemsText: 'Was einer Kette fehlt, steht an der Kette selbst, und eine abgelehnte Änderung wird an derselben Stelle erklärt. Gespeichert wird immer nur die eine Kette, an der du gerade arbeitest; die übrigen bleiben so, wie du sie aufgeklappt hast.',
            tip: 'Beim ersten Öffnen liegen fertige Ketten bereit, eine je Kombination. Wer eine davon ersetzt, behält sie: ergänzt wird nur, wofür noch keine steht.',
        },
        inventoryMovements: {
            title: 'Vorgänge',
            subtitle: 'Was gerade unterwegs ist, und wer als Nächstes dran ist.',
            whatIs: 'Was ist ein Vorgang?',
            whatIsText: 'Ein Vorgang hält fest, dass ein Teil den Besitzer oder den Ort wechselt: eine Ausgabe, '
                + 'eine Rückgabe, ein Tausch oder eine Anfrage beim Verband. Alles, was Ausrüstung bewegt, läuft '
                + 'darüber, damit niemand im Nachhinein raten muss, wo ein Teil geblieben ist.',
            purposeTitle: 'Die vier Arten',
            purposeIssue: 'Ausgabe - ein Teil geht an ein Mitglied oder ins Lager.',
            purposeReturn: 'Rückgabe - ein Teil kommt zurück an die Wache oder an den Verband.',
            purposeExchange: 'Tausch - ein Teil geht zurück und ein Ersatz kommt dafür.',
            purposeOrdered: 'Ein Tausch mit „Bestellt“ wartet auf eine Beschaffung, weil im Lager kein passender Ersatz lag.',
            purposeRequest: 'Anfrage - die Wache bittet den Verband um ein Teil, das sie nicht hat. Das geht '
                + 'nur, wenn der Verband sein Material in Ember führt. Sonst notiert die Wache die Anfrage als '
                + 'Beschaffung.',
            noStatusTitle: 'Kein Status, sondern Schritte',
            noStatusText: 'Ein Vorgang hat keinen Status, den jemand setzt. Er hat einen Ablauf aus Schritten, und '
                + 'auf einem davon steht er gerade. Jeder Schritt gehört einer Partei: der Wache, dem Mitglied oder '
                + 'dem Träger. Wer dran ist, bestätigt seinen Schritt, und damit rückt der Vorgang genau eine '
                + 'Stelle weiter.',
            noStatusRead: 'Ein Schritt ist nach dem Zustand benannt, den er herstellt. In der Zeile steht deshalb der '
                + 'Schritt, der schon wahr ist, und auf dem Knopf daneben steht der nächste: ihn zu drücken heißt zu '
                + 'bestätigen, dass jetzt auch das stimmt.',
            noStatusWhere: 'Wo ein Vorgang steht, wird an den Teilen abgelesen. Deshalb gibt es kein Feld, das dem '
                + 'Lager widerspricht, und deshalb legt „Richtigstellen" die Teile um, statt eine Stufe zu setzen.',
            ownerTitle: 'Wem das Teil gehört',
            ownerText: 'Jede Zeile und jede Vorgangsseite nennt den Eigentümer beim Namen: die Wache oder den '
                + 'Verband, wenn er in Ember geführt wird. Davon hängt ab, welchen Ablauf ein Vorgang nimmt und wohin '
                + 'ein Teil am Ende zurückgeht.',
            createTitle: 'Einen Vorgang starten',
            createText: 'Der Knopf „Vorgang starten" führt durch fünf Fragen: was passieren soll, mit wem, um '
                + 'welches Teil es geht, warum, und zuletzt der Ablauf, den diese Antworten ergeben. Der Ablauf '
                + 'steht auf dem Bild, bevor irgendetwas gespeichert wird.',
            createPrefilled: 'Wird der Vorgang von einer Seite aus gestartet, die die Antworten schon kennt, etwa '
                + 'vom Inventar eines Mitglieds, fragt der Assistent nur noch das Fehlende.',
            createNoFlow: 'Gibt es für die Kombination keinen hinterlegten Ablauf, zeigt der letzte Schritt das an und '
                + 'verlinkt die Abläufe in den Einstellungen. Ohne Ablauf lässt sich nichts starten.',
            filterTitle: 'Liste eingrenzen und sortieren',
            filterText: 'Über der Liste steht ein Suchfeld für Name, Teil und Kennzeichnung. Gefiltert wird über das '
                + 'Filter-Symbol einer Spaltenüberschrift: „Worum es geht" nach Inventar, „Art" nach der Art des '
                + 'Vorgangs und „Schritt" nach Status, nach wem dran ist und nach dem erreichten Schritt. Die Filter '
                + 'wirken zusammen, du kannst also alle offenen Helm-Tausche zeigen lassen, bei denen der Verband dran ist.',
            filterOrderText: 'Voreingestellt stehen die Zeilen oben, bei denen jemand hier etwas tun kann. Ein '
                + 'Klick auf das Sortier-Symbol einer Spaltenüberschrift sortiert nach dieser Spalte, ein zweiter '
                + 'dreht die Reihenfolge um.',
            filterExportText: 'Der Export als PDF beginnt mit den Zeilen, die die Filter übrig lassen: alle sind '
                + 'angehakt, und du nimmst die Haken weg, die nicht mit sollen. Zusätzliche Profilfelder lassen sich '
                + 'dazunehmen, bevor du herunterlädst.',
            datesText: 'Rechts steht, wann ein Vorgang gestartet wurde und wann er zuletzt bewegt wurde. Das zweite '
                + 'Datum ist das, an dem man liegen gebliebene Vorgänge erkennt.',
            asMember: 'Als Mitglied',
            asMemberText: 'Du siehst deine eigenen Vorgänge. Liegt der Schritt bei dir, etwa weil ein Teil bei dir '
                + 'angekommen ist, bestätigst du ihn hier, und erst damit ist der Ablauf weiter.',
            asMemberManager: 'Als Erziehungsberechtigter',
            asMemberManagerText: 'Du siehst die Vorgänge deiner verwalteten Mitglieder, startest welche für sie '
                + 'und bestätigst die Schritte, die bei ihnen liegen.',
            asManager: 'Als Verwalter',
            asManagerText: 'Du siehst alle Vorgänge der Wache. Du kannst:',
            managerAcknowledge: 'Den Schritt bestätigen, der bei der Wache liegt.',
            managerName: 'Das neue Teil benennen, sobald der Vorgang an dem Schritt steht, der danach fragt. Zur '
                + 'Auswahl stehen dort nur freie Teile aus demselben Inventar und desselben Eigentümers: nichts, was '
                + 'jemand trägt, was vermisst wird oder was ein anderer Vorgang schon zugesagt hat. Ist das Teil neu '
                + 'und noch nicht erfasst, legst du es an derselben Stelle an.',
            managerForce: 'Einen Schritt erzwingen, der einer anderen Partei gehört. Das steht mit Namen und Notiz '
                + 'im Verlauf.',
            managerCorrect: 'Einen Vorgang richtigstellen, wenn die Teile in Wirklichkeit anders liegen als '
                + 'eingetragen.',
            managerExport: 'Die Liste als PDF exportieren.',
            tip: 'Jeder Vorgang hat einen Verlauf. „Ablauf ansehen" zeigt jeden Schritt mit Datum, Partei und der '
                + 'Notiz, die dabei geschrieben wurde.',
        },
        inventoryMembers: {
            title: 'Mitglieder & Inventar',
            subtitle: 'Welches Mitglied hat welche Ausrüstung?',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du eine Übersicht aller Mitglieder und ihrer zugewiesenen Ausrüstung. Du kannst nach Gruppen und Rollen filtern.',
            procuringText: 'Nutzt eure Wache die Beschaffung, steht „Beschaffung“ in der Spalte eines Inventars, solange für das Mitglied dort eine Beschaffung geplant oder bestellt ist.',
            customizeTitle: 'Anzeige anpassen',
            customizeText: 'Du kannst wählen, welche Inventare als Spalten angezeigt werden und welche Informationen (Name, interne ID, Größe) pro Gegenstand sichtbar sind.',
            filterTitle: 'Filter',
            filterText: 'Nutze die Filter, um die Mitgliederliste einzugrenzen.',
            restrictionText: 'Über den Einschränkungs-Filter kannst du nach Gruppen, Tags und Mitgliedstypen filtern.',
            exportTitle: 'Export',
            exportText: 'Exportiere die Übersicht als CSV oder PDF - zum Beispiel für den Druck.',
            exportModeText: 'Im Export-Modus kannst du einzelne Mitglieder auswählen und zusätzliche Profilfelder hinzufügen.',
            tip: 'Diese Seite ist nur für Inventarverwalter sichtbar.',
        },
        inventoryManage: {
            title: 'Inventar verwalten',
            subtitle: 'Inventare und Gegenstände anlegen und bearbeiten.',
            whatIs: 'Was ist ein Inventar?',
            whatIsText: 'Ein Inventar ist eine Kategorie von Ausrüstung - zum Beispiel „Helme", „Jacken" oder „Stiefel". Innerhalb eines Inventars erstellst du einzelne Gegenstände.',
            createTitle: 'Inventar erstellen',
            createName: 'Gib einen Namen ein (z.B. „Schutzkleidung").',
            createType: 'Wähle den Typ: Eigentum der Wache, Eigentum des Trägers, oder Gemischt, wo pro '
                + 'Gegenstand entschieden wird. Gehört die Ausrüstung dem Träger, entstehen die einzelnen '
                + 'Gegenstände erst bei der Zuweisung. Stellst du den Typ später um, werden die vorhandenen '
                + 'Gegenstände auf den neuen Eigentümer umgestellt; nur geliehene Gegenstände behalten ihren. '
                + 'In einem gemischten Inventar legst du den Eigentümer auch beim Ausgeben fest und kannst ihn '
                + 'beim Bearbeiten eines Gegenstands ändern, solange er im Lager der Wache liegt.',
            createSizes: 'Aktiviere Größen, wenn die Gegenstände in verschiedenen Größen vorkommen (z.B. S, M, L).',
            kindsTitle: 'Einheitlich oder Sammlung',
            kindsText: 'Beim Anlegen wählst du, was das Inventar enthält. Ein einheitliches Inventar hält eine Sache '
                + 'in vielen Exemplaren: das Regal voller Blousons, wo jedes Stück dasselbe Ding ist. Eine Sammlung '
                + 'hält verschiedene Dinge, die zusammengehören.',
            kindsExampleText: 'Die Kiste mit zwölf Funkgeräten in drei Farben, dazu eine Ladestation und eine '
                + 'Antenne, ist eine Sammlung. „Funkgerät“ ist darin eine Art, und die Farbe ist ein Feld an dieser '
                + 'Art. Ladestation und Antenne tragen gar keine Art, sie liegen lose in der Sammlung, und das ist '
                + 'der Normalfall für alles, was es nur einmal gibt.',
            kindsWhyText: 'Nur ein einheitliches Inventar kennt Größen, Vorgaben, Beschaffungen und Tausche, denn „jeder braucht '
                + 'eines“ und „drei nachbestellen“ ergeben bei einer Kiste mit lauter Verschiedenem keinen Sinn. Nur '
                + 'eine Sammlung kennt Arten. Umstellen lässt sich das, solange nichts davon daran hängt.',
            badgesText: 'Auf jeder Inventar-Karte stehen Abzeichen: wem es gehört, ob es Größen führt und ob es '
                + 'einheitlich oder eine Sammlung ist. Bei einer Sammlung steht daneben, wie viele Arten in ihr angelegt sind.',
            shareTitle: 'Teilen ein- und ausschalten',
            shareText: 'Darfst du die Ausleihe verwalten, steht auf jeder Karte auch, ob das Inventar den '
                + 'Partnerwachen angeboten wird. Der Knopf mit dem Teilen-Zeichen öffnet die Entscheidung: anbieten '
                + 'oder zurückhalten, allen Partnerwachen oder nur bestimmten. „Eintrag entfernen“ macht es wieder '
                + 'zu einem Inventar, über das nichts festgelegt ist, und damit zu einem, das niemand angeboten bekommt.',
            shareExternalText: 'Bei einem externen Inventar steht davon nichts. Die Sachen darin gehören dem Kreis '
                + 'oder Verband über deiner Wache, und was deiner Wache nicht gehört, kann sie auch nicht verleihen.',
            itemsTitle: 'Gegenstände hinzufügen',
            itemsText: 'Innerhalb eines Inventars kannst du einzelne Gegenstände anlegen. Jeder Gegenstand kann einen Namen, eine interne Kennung und eine Größe haben.',
            itemsExternal: 'Bei externen Inventaren werden Gegenstände automatisch erstellt, wenn sie einem Mitglied zugewiesen werden.',
            assignTitle: 'Gegenstände zuweisen',
            assignText: 'Du kannst einen Gegenstand einem Mitglied zuweisen, zurücknehmen oder umzuweisen. Der Verlauf jeder Zuweisung wird automatisch gespeichert.',
            assignLastBoxText: 'Lag ein Gegenstand vor der Ausgabe in einem Behälter, ist beim Zurücknehmen „Zurück in" mit diesem Behälter schon angehakt, und ohne Haken bleibt er ohne Ort und der Behälter wird vergessen.',
            lossTitle: 'Vermisstes Material',
            lossText: 'Mitglieder melden Material, das ihnen zugewiesen ist, selbst als vermisst; eine Betreuung kann das für die betreute Person übernehmen. Du brauchst dafür nichts freizuschalten.',
            lossNoteText: 'Über den Schalter „Notiz beim Melden verlangen" entscheidest du, ob dabei eine kurze Erklärung Pflicht ist. Was geschrieben wurde, steht anschließend beim Gegenstand.',
            scanTitle: 'Barcode-Suche',
            scanText: 'Scanne einen Barcode oder gib eine interne Kennung ein, um direkt zum Gegenstand zu springen.',
            cardsTitle: 'Inventar-Karten',
            cardsText: 'Jede Karte zeigt ein Inventar mit Anzahl, verlorenen und verliehenen Gegenständen.',
            tip: 'Nutze „Ausgeben" für eine schnelle Zuweisung - das erstellt automatisch einen neuen Gegenstand und weist ihn dem Mitglied zu.',
        },
        inventoryRequirements: {
            title: 'Benötigte Ausrüstung',
            subtitle: 'Definiere, welche Ausrüstung Mitglieder brauchen.',
            whatIs: 'Was sind Anforderungen?',
            whatIsText: 'Anforderungen legen fest, welche Ausrüstung Mitglieder eines bestimmten Nutzertyps oder einer Gruppe besitzen sollen. Zum Beispiel: „Jedes Teammitglied braucht 1 Helm und 1 Jacke."',
            createTitle: 'Anforderung erstellen',
            createRoleOrGroup: 'Wähle ob die Anforderung für einen Nutzertyp oder eine Gruppe gilt.',
            createInventory: 'Wähle das Inventar (z.B. „Helme").',
            createQuantity: 'Gib die Anzahl an (z.B. 1).',
            tip: 'Anforderungen werden bei der Inventarprüfung verwendet, um zu sehen, ob alle Mitglieder vollständig ausgestattet sind.',
        },
        lendingCollect: {
            title: 'Was ein Termin braucht',
            subtitle: 'Ausrüstung für einen Termin vormerken und Fehlendes leihen.',
            whatIs: 'Wozu ist das gut?',
            whatIsText: 'Das Inventar weiß, was die Wache besitzt, und der Termin weiß, wer kommt. Keines von beiden wusste bisher, dass der Leistungsmarsch am Samstag vierzehn Garnituren und einen Anhänger braucht. Auf der Registerkarte Ausrüstung eines Termins steht genau das.',
            seriesText: 'Bei einem wiederkehrenden Termin gilt eine Zeile für jeden seiner Termine. Ein einzelner Termin kann zusätzlich etwas eintragen, ohne die anderen anzufassen: der eine Dienst im Jahr, für den auch der Anhänger gebraucht wird.',
            linesTitle: 'Die Zeilen',
            linesText: 'Eine Zeile benennt ein bestimmtes Stück, fragt nach einer Anzahl einer Art aus einer Sammlung oder nach einer Anzahl aus einem ganzen einheitlichen Inventar.',
            pickText: 'Gesucht wird durch Tippen: ein paar Buchstaben aus dem Namen genügen, und jeder Treffer zeigt gleich, in welchem Inventar er liegt und wie viele Stücke davon an der Wache sind. Eine Liste zum Durchscrollen gibt es nicht mehr, denn bei ein paar hundert Stücken war sie ohnehin nicht mehr zu lesen.',
            tooManyText: 'Steht neben einer Art oder einem Inventar eine kleinere Zahl als die verlangte, weist der Dialog sofort darauf hin. Verboten wird es nicht: Was fehlt, lässt sich eintragen und danach bei den Partnerwachen suchen. Gezählt wird, was die Wache überhaupt besitzt; was an einem bestimmten Termin noch frei ist, steht neben der Zeile im Ausrüstungs-Reiter, weil eine Zeile für alle Termine gilt und nicht nur für einen.',
            leadText: 'Ausrüstung ist länger weg als der Termin dauert. Die Funkgeräte werden am Vorabend geholt und kommen am Montag zurück, deshalb trägt jede Zeile ein, wie viele Stunden vorher sie schon aus dem Regal ist und wie lange danach noch. Ein Tag in jede Richtung ist der Normalfall und voreingestellt.',
            coverTitle: 'Was gedeckt ist',
            coverText: 'Neben jeder Zeile steht, woher die Stücke kommen: eigene, geliehene und angefragte. Eine geliehene Kiste ist an der eigenen Wache eine ganz gewöhnliche Zeile und zählt deshalb mit, sonst würde eine Lücke gemeldet, die vor einer Woche geschlossen wurde.',
            overClaimText: 'Zwei Termine dürfen dasselbe Wochenende mit demselben Anhänger planen. Das wird angezeigt und nennt die beteiligten Termine, statt den zweiten zu verbieten: Planen heißt aufschreiben, und ein Werkzeug, das einen Konflikt nicht aufschreiben lässt, verschiebt ihn nur auf den Samstag.',
            borrowTitle: 'Fehlendes leihen',
            borrowText: 'Fehlt etwas, führt ein Knopf auf die Seite, auf der sich zusammenstellen lässt, was die Partnerwachen anbieten. Angeboten wird dort nach Art gezählt und nicht nach ganzer Sammlung, damit „vier blaue“ auch vier blaue werden. Jedes Angebot zeigt das Foto, das die Partnerwache dafür hinterlegt hat, sonst ihr Symbol.',
            sendText: 'Nichts wird zurückgehalten, solange die Liste wächst. Vor dem Senden wird noch einmal gezählt und angezeigt, was sich geändert hat. Die Liste geht als eine Anfrage je Wache hinaus, und der Knopf zeigt, wie viele das sind.',
            tip: 'Die angefragte Wache sieht nur den Namen des Termins und den Zeitraum. Alles andere am Termin bleibt bei euch.',
            setsTitle: 'Sets der Partnerwachen',
            setsText: 'Unter den Angeboten stehen auch die Sets der Partnerwachen, zum Beispiel ein Zelt mit Bänken. Mit „Übernehmen“ kommen seine Teile in deine Liste, zusammengezählt mit Zeilen derselben Art. Ein Set lässt sich so oft übernehmen, wie Sets frei sind.',
            setsMessageText: 'Beim Senden beginnt die Anfrage an die Wache mit einer ersten Nachricht wie „1x Zeltpaket“. So weiß die Wache, welche Sets gemeint sind.',
            sampleStation: 'FF Nordstadt',
            sampleInventory: 'Festausstattung',
            sampleSet: 'Zeltpaket',
            sampleKind: 'Bierbank',
        },
        inventoryChecks: {
            title: 'Inventarprüfung',
            subtitle: 'Überprüfe, ob alle Mitglieder ihre Ausrüstung haben.',
            whatIs: 'Was ist eine Inventarprüfung?',
            whatIsText: 'Bei einer Inventarprüfung gehst du Mitglied für Mitglied durch und prüfst, ob die zugewiesene Ausrüstung noch vorhanden ist. Wie eine Bestandsaufnahme.',
            howToTitle: 'So läuft eine Prüfung ab',
            step1: 'Wähle ein Mitglied aus der Liste.',
            step2: 'Klicke auf Prüfung starten.',
            step3: 'Pro zugewiesenem Gegenstand hast du zwei Knöpfe: der grüne Haken heißt vorhanden, das '
                + 'rote Kreuz heißt verloren. „Nicht im Besitz" gilt nicht dem Gegenstand, sondern einer leeren '
                + 'Stelle: jemand müsste laut Vorgabe etwas haben, hat aber nichts eingetragen.',
            step4: 'Klicke auf Prüfung abschließen.',
            sortTitle: 'Sortierung',
            sortText: 'Klicke auf das Sortier-Symbol einer Spaltenüberschrift, um nach dieser Spalte zu sortieren, etwa nach Name oder letztem Prüfdatum. Mit dem Filter-Symbol daneben grenzt du die Liste ein, zum Beispiel auf Mitglieder, die noch nie geprüft wurden.',
            lastCheckTitle: 'Letzte Prüfung ansehen',
            lastCheckText: 'Klicke auf das Augen-Symbol neben einem Mitglied, um die Ergebnisse der letzten Prüfung einzusehen.',
            resultsTitle: 'Ergebnisse',
            resultsText: 'Du kannst die Ergebnisse der letzten Prüfung jederzeit einsehen. Verlorene Gegenstände stehen automatisch unter Inventar → Organisation → Verloren.',
            tip: 'Passt für eine leere Stelle nichts aus dem Bestand, kannst du dort direkt eine Beschaffung vormerken.',
        },
        inventoryProcurement: {
            title: 'Beschaffung',
            subtitle: 'Neue Ausrüstung bestellen und nachverfolgen.',
            whatIs: 'Was ist die Beschaffung?',
            whatIsText: 'Wenn Ausrüstung fehlt, kaputt oder verloren ist, erstellst du hier eine Beschaffungsanfrage. Das ist wie eine Bestellliste - du notierst, was gebraucht wird.',
            createTitle: 'Beschaffung erstellen',
            createInventory: 'Wähle das Inventar (z.B. „Helme").',
            createMember: 'Wähle das Mitglied, das den Gegenstand braucht.',
            createSize: 'Wähle optional eine Größe.',
            createNotes: 'Füge Notizen hinzu (z.B. „Eilig, alter Helm gerissen").',
            createOwner: 'In einem gemischten Inventar wählst du, wem das Stück gehört: der Wache oder dem '
                + 'Träger. In einem internen Inventar gehört es immer der Wache, in einem externen immer dem Träger.',
            outsideTitle: 'Anfragen bei einem Träger ohne Ember',
            outsideText: 'Führt der Träger deiner Wache sein Material nicht in Ember, kann er dort weder etwas '
                + 'schicken noch ablehnen. Eine Anfrage bei ihm notierst du dann über „Anfrage notieren“ in der '
                + 'Übersicht des Inventars. Angeboten werden dabei nur externe und gemischte Inventare. Die Anfrage '
                + 'steht als Beschaffung eines Stücks des Trägers in der Liste, mit dem Hinweis „Beim Träger '
                + 'angefragt“. Ein Mitglied anzugeben ist dabei freiwillig.',
            outsideFulfilled: 'Kommt das Stück an, markierst du die Beschaffung als erledigt. Ember erfasst es als '
                + 'Stück des Trägers, das bei deiner Wache liegt.',
            fulfilledTitle: 'Erledigt',
            fulfilledText: 'Ist die Ausrüstung angekommen, markiere die Beschaffung als erledigt. Ember erfasst das '
                + 'Teil und startet die Ausgabe an das Mitglied: es liegt im Lager und ist vorgemerkt, bis jemand es '
                + 'übergibt und den Schritt bestätigt. War die Bestellung für das Lager, bleibt das Teil dort. Erledigte '
                + 'Beschaffungen stehen danach eingeklappt unter „Erledigt“ unter den offenen, die neuesten zuerst.',
            fromStockTitle: 'Aus dem Lager ausgeben',
            fromStockText: 'Liegt ein passendes Stück (gleiches Inventar, gleiche Größe) bereits frei im Lager der Wache, '
                + 'zeigt die Beschaffung an, wie viele es sind. Mit „Aus dem Lager ausgeben" wählst du eines davon aus: '
                + 'Ember startet die Ausgabe an das Mitglied als Vorgang und markiert die Beschaffung als erledigt, '
                + 'ohne ein neues Teil zu erfassen.',
            statesTitle: 'Geplant und bestellt',
            statesText: 'Eine neue Beschaffung ist zuerst geplant. Hast du sie beim Händler bestellt, klickst du auf „Als bestellt markieren“. Die Beschaffung zeigt dann, wann und von wem sie bestellt wurde. Mit „Zurück auf geplant“ nimmst du das zurück. Erledigt werden kann eine Beschaffung in beiden Zuständen.',
            totalsTitle: 'Zu beschaffen',
            totalsText: 'Über der Liste steht, wie viel noch zu beschaffen ist: eine Zeile je Inventar und Größe, geplant und bestellt getrennt gezählt. Ein Klick auf eine Zeile zeigt nur deren Beschaffungen, „Alle zeigen“ wieder alle.',
            replaceTitle: 'Ersatz für Verlorenes und Beschädigtes',
            replaceText: 'Unter Organisation → Verloren und → Beschädigt bestellt „Nachbeschaffen“ den Ersatz für ein Stück. An der Beschaffung steht das Stück, das sie ersetzt. Ist sie erledigt, wird das alte Stück als ersetzt ausgebucht und bleibt im Verlustbuch erhalten. Ein Stück hat immer nur eine offene Beschaffung als Ersatz.',
            swapTitle: 'Bestellungen für einen Tausch',
            swapText: 'Eine Beschaffung kann aus einem Tausch entstehen, wenn im Lager kein passender Ersatz liegt. Sie führt dann zu diesem Tausch. '
                + 'Markierst du sie als erledigt oder gibst ein Stück aus dem Lager aus, wird das Teil zum Ersatz dieses Tauschs, '
                + 'statt eine eigene Ausgabe zu starten. Brichst du den Tausch ab, bleibt die Bestellung als eigene Beschaffung.',
            priceTitle: 'Kosten',
            priceText: 'Unter „Kosten“ bekommt eine Beschaffung ihren Preis. Er gehört zur Beschaffung und '
                + 'ist für alle sichtbar, die die Beschaffungen sehen.',
            invoiceText: 'Führt die Organisation ihre Finanzen in Ember, lässt sich eine eingehende Rechnung verknüpfen, die '
                + 'offen oder bezahlt ist und die du in den Finanzen einsehen kannst. Belege von Erstattungen lassen sich '
                + 'nicht verknüpfen. Eine Rechnung kann mehrere '
                + 'Beschaffungen abdecken. Ihr Betrag wird dann gleichmäßig auf alle verteilt. Ein von Hand gesetzter '
                + 'Preis bleibt dabei erhalten, die übrigen Beschaffungen teilen sich den Rest. Wird der Preis geleert, '
                + 'bekommt die Beschaffung wieder ihren Anteil.',
            handInText: 'Liegt die Rechnung noch nicht in den Finanzen, wird sie hier hochgeladen. Sie kommt in den '
                + 'Posteingang der Finanzen und wird dort geprüft. Sobald sie geprüft ist, bekommen ihre Beschaffungen '
                + 'ohne Preis ihren Anteil am Betrag.',
            visibilityText: 'Wer die Rechnung in den Finanzen einsehen kann, sieht sie mit Absender, Nummer und Betrag '
                + 'und gelangt mit einem Klick zu ihr. Alle anderen sehen nur, ob sie offen, bezahlt oder storniert ist, '
                + 'und solange sie im Posteingang liegt nur „Rechnung eingereicht“.',
            budgetText: 'Führt die Organisation ihre Finanzen in Ember, wird unter „Kosten“ auch das Budget gewählt, gegen das '
                + 'die Beschaffung bestellt ist. Zur Wahl stehen die Budgets dieses und späterer Geschäftsjahre, die du '
                + 'verantwortest, mit ihren Teilen; die Finanzverwaltung wählt jedes Budget. Ein Budget nur einzusehen reicht '
                + 'nicht, denn für Bestelltes stehen die Verantwortlichen ein. Ein schon gewähltes Budget bleibt beim Speichern '
                + 'erhalten. Ist die Beschaffung bestellt, zählt sie im Haushaltsplan als bestellt, bis sie bezahlt ist. Den Namen des Budgets sehen nur diejenigen, die es im Haushaltsplan sehen; alle anderen '
                + 'sehen nur, dass eines gewählt ist.',
            reimbursementText: 'Hat ein Mitglied die Ausrüstung selbst gekauft und eine Erstattung dafür bekommen, wird statt '
                + 'einer Rechnung die bezahlte Erstattung verknüpft. Ihr Betrag wird wie bei einer Rechnung als Preis verteilt. '
                + 'Verknüpfen kann, wer die Erstattung bearbeitet oder die Bücher ihres ganzen Kontos führt. Alle anderen sehen '
                + 'nur den Preis und ob die Erstattung bezahlt ist, nie den Beleg.',
            costsTitle: 'Kosten',
            costsText: 'Unter der Übersicht stehen die Kosten je Inventar: was bestellt und noch nicht geliefert ist, '
                + 'und was im laufenden Geschäftsjahr geliefert wurde. Beschaffungen ohne Preis werden als „ohne Preis“ '
                + 'gezählt. Ist die verknüpfte Rechnung storniert, zählt ihr Preis nicht mit.',
            tip: 'Beschaffungen können auch direkt aus Tausch-Anfragen oder der Inventarprüfung erstellt werden.',
        },
        inventoryLending: {
            title: 'Verleih-Übersicht',
            subtitle: 'Was eure Wache verleiht und was sie ausleiht, auf einen Blick.',
            whatIs: 'Was zeigt die Übersicht?',
            whatIsText: 'Die Übersicht ist die erste Seite des Verleihs. Sie zeigt, was ihr verleiht und was ihr ausleiht. Jede Anfrage steht in dem Block, der ihren nächsten Schritt zeigt.',
            whatIsText2: 'Darunter stehen alle Anfragen in beide Richtungen in einer Tabelle. Mit den Filtern grenzt du sie nach Richtung, Status, Wache oder Tagen ein.',
            borrowTitle: 'Ausleihen',
            lend: 'Verleihen',
            lendText: 'Unter „Wir verleihen“ sagst du bei neuen Anfragen gleich zu oder ab. Darunter steht, was diese Woche herausgegeben wird, was gerade unterwegs ist und was überfällig ist. Bei Überfälligem erinnert „Erinnern“ die andere Wache.',
            borrowText: '„Wir leihen aus“ zeigt eure Anfragen, die noch auf Antwort warten, was ihr diese Woche abholt, welche Ausrüstung von Partnerwachen gerade bei euch ist und was ihr bald zurückgebt. Wer nur das Inventar lesen darf, sieht hier nur die Ausrüstung, die gerade bei euch ist.',
            blocksText: 'Jeder Block zeigt bis zu fünf Einträge. Hat er mehr, öffnet „Alle anzeigen“ ihn ganz.',
            borrowedTitle: 'Geliehene Ausrüstung bei euch',
            borrowedText: 'Was euch eine Partnerwache geliehen hat, liegt bei euch im Regal „Geliehene Ausrüstung“. Ihr könnt es in einen Behälter legen, an ein Mitglied ausgeben und mitprüfen. Ändern, weiterverleihen und löschen kann nur die Wache, der es gehört.',
            borrowedSnapshot: 'Bezeichnung und Kennung werden bei der Übergabe kopiert und danach nicht nachgeführt. Fehlt in der Prüfung ein geliehenes Stück, wird das vermerkt, aber nicht als Verlust gemeldet. Sagt es der Wache über die Anfrage.',
            borrowedReturn: 'Wird die Ausleihe als zurückgegeben eingetragen, verschwindet das Stück aus dem Regal. Die Anfrage bleibt auf beiden Seiten im Verlauf.',
            tableTitle: 'Alle Anfragen',
            tableText: 'Ein Klick auf die Wache öffnet die Anfrage mit allen Details und den Nachrichten. Die neuesten Anfragen stehen oben.',
            otherInstanceTitle: 'Partnerwachen auf anderen Instanzen',
            otherInstanceText: 'Eine Partnerwache, die auf einer anderen Ember-Instanz läuft, leiht genauso wie eine auf eurer eigenen: Ihr seht, was sie anbietet, stellt eine Anfrage, und sie sagt zu, gibt die Ausrüstung heraus und nimmt sie zurück. Jede Wache führt die Anfrage bei sich, und jeder Schritt der einen erscheint auch bei der anderen.',
            otherInstanceText2: 'Damit das klappt, müssen beide Instanzen eine Version haben, die das Ausleihen zwischen Instanzen kennt. Solange die Partnerwache noch nicht aktualisiert hat, taucht sie in den Angeboten nicht auf.',
            statusTitle: 'Die 6 Status-Stufen',
            statusRequestedDesc: 'Angefragt - Die Anfrage wurde gestellt und wartet auf Antwort.',
            statusApprovedDesc: 'Genehmigt - Die Anfrage wurde angenommen.',
            statusLentDesc: 'Verliehen - Die Ausrüstung wurde übergeben.',
            statusReturnedDesc: 'Zurückgegeben - Die Ausrüstung wurde zurückgebracht.',
            statusDeclinedDesc: 'Abgelehnt - Die Anfrage wurde abgelehnt.',
            statusClosedDesc: 'Abgeschlossen - Der Vorgang ist beendet.',
            tip: 'Neue Ausrüstung von Partnerwachen findest du über „Katalog“ in der Seitenleiste. Dort legst du sie in die Anfrageliste.',
        },
        inventoryLendingCalendar: {
            title: 'Kalender',
            subtitle: 'Wann welche Ausrüstung verliehen oder gesperrt ist.',
            whatIs: 'Was zeigt der Kalender?',
            whatIsText: 'Jedes Inventar, das ihr verleiht, ist eine Zeile. Die Spalten sind Tage, vier Wochen auf einmal. Mit „+“ klappst du die Arten eines Inventars auf.',
            barsText: 'Jede Anfrage ist ein Balken: umrandet, solange sie offen ist, gefüllt, wenn ihr zugesagt habt, dunkel, solange die Ausrüstung unterwegs ist, und rot, wenn sie überfällig ist. Ein überfälliger Balken reicht bis heute, denn die Ausrüstung fehlt, bis sie zurück ist. Ein Klick öffnet die Anfrage.',
            clashText: 'Ein roter Tag zeigt, dass an diesem Tag mehr angefragt und zugesagt ist, als ihr habt.',
            blockTitle: 'Sperrzeiten',
            blockText: 'Ziehst du mit der Maus über die Tage eines Inventars oder einer Art, sperrst du es oder sie für diese Zeit. Ziehst du über die Daten oben, sperrst du die ganze Wache. Die Liste aller Sperrzeiten erreichst du über „Sperrzeiten als Liste“.',
            blockScopeText: 'Im Fenster legst du fest, was gesperrt wird: alles, eine Anzahl, egal welche, oder bestimmte Gegenstände. Bei einem Inventar mit Arten kannst du alles oder eine Anzahl auf eine Art beschränken. Bestimmte Gegenstände wählst du aus einer Liste mit Suche, zum Beispiel drei Spiele für das eigene Zeltlager.',
            blockDrawTitle: 'So sieht eine Sperre aus',
            blockDrawText: 'Was ganz gesperrt ist, ist schraffiert. Eine gesperrte Anzahl oder gesperrte Gegenstände stehen als gestrichelter Balken „Gesperrt · 4“ in der Zeile und zählen bei den roten Tagen mit.',
            exampleTitle: 'So sieht der Kalender aus',
            tip: 'Ohne Maus trägst du eine Sperrzeit über „Sperrzeit eintragen“ ein.',
        },
        inventoryLendingOffer: {
            title: 'Angebot',
            subtitle: 'Was eure Wache Partnerwachen anbietet, mit Text und Foto.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier siehst du eure Inventare so, wie Partnerwachen sie im Katalog sehen. Unter jedem Inventar stehen seine Arten. Bei einem Inventar aus verschiedenen Dingen steht jedes Stück einzeln da.',
            shareText: 'In jeder Zeile wählst du, wem sie angeboten wird: niemandem, allen Partnern oder ausgewählten Partnern. Eine Art kann „Wie das Produkt“ bleiben, ein Stück „Wie die Art“. Beide lassen sich auch zurückhalten.',
            howTo: 'Wie pflege ich das Angebot?',
            textText: 'Mit „Text und Foto“ schreibst du, was Partnerwachen lesen, und siehst gleich die Vorschau. Ein Foto lädst du im selben Fenster hoch. Ein Hinweis zeigt, wo noch Text oder Foto fehlen.',
            bulkText: 'Hakst du mehrere Zeilen an, kannst du sie auf einmal anbieten oder zurückziehen. Ziehst du ein Inventar zurück, gilt das auch für seine Arten und Stücke. Einzelne Stücke eines Inventars aus gleichen Dingen behalten ihre Freigabe; die findest du auf der Seite des Inventars.',
            viewAsText: 'Mit „Ansehen als“ wählst du eine Partnerwache. Grau wird dann alles, was ihr dieser Wache nicht anbietet. Was gerade verliehen oder gesperrt ist, bleibt angeboten und fehlt nur so lange im Katalog.',
            exampleTitle: 'So sieht ein Inventar aus',
            tip: 'Die Filter oben zeigen nur Angebotenes, nur Nicht-Angebotenes oder alles ohne Beschreibung oder Foto.',
            setsText: 'Unter einem Inventar aus verschiedenen Dingen stehen seine Sets, zum Beispiel ein Funkkoffer mit vier Geräten. Mit „Set anlegen“ machst du ein neues. Ein Set ist „Als Ganzes angeboten“, wenn eine Partnerwache alle seine Teile angeboten bekommt. Im Beispiel liegt der Koffer nicht im Angebot, deshalb ist das Set nicht ganz angeboten.',
            sampleSet: 'Funkkoffer',
        },
        inventoryLendingCatalog: {
            title: 'Katalog',
            subtitle: 'Ausrüstung von Partnerwachen finden.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier siehst du alles, was eure Partnerwachen anbieten. Jede Kachel ist ein Inventar einer Wache, zum Beispiel ihre Funkgeräte oder ihre Spiele.',
            searchText: 'Die Suche findet Namen und Beschreibungen von Inventaren, Arten und Einzelstücken. So findest du auch ein bestimmtes Spiel in einem Inventar voller Spiele.',
            howTo: 'Wie finde ich etwas?',
            daysText: 'Wähle zuerst die Tage, an denen ihr die Ausrüstung braucht. Dann zeigen die Kacheln, was an diesen Tagen frei ist. Ohne Tage zeigen sie, was heute frei ist.',
            filterText: 'Mit „Wache“ zeigst du nur eine Partnerwache. „Nur Wachen in der Anfrageliste“ zeigt nur Wachen, bei denen schon etwas in der Anfrageliste liegt. So wird es eine Anfrage weniger.',
            tileText: 'Ein Klick auf eine Kachel öffnet die Produktseite mit allen Arten, Einzelstücken und dem Kalender. Ein grünes Zeichen auf der Kachel zeigt, wie viel davon schon in der Anfrageliste liegt.',
            setText: 'Manche Wachen bieten Sets an, zum Beispiel ein Zelt mit Bänken. Ein Set hat eine eigene Kachel direkt nach seinem Inventar, mit „Set aus …“ darunter. Sie zeigt, wie viele ganze Sets frei sind, und öffnet die Produktseite beim Set.',
            exampleTitle: 'So sieht die Seite aus',
            tip: 'Die Tage und die Suche stehen in der Adresse. So kannst du einen Link wie „Funkgeräte am 12.“ weitergeben.',
            sampleSet: 'Zeltpaket',
            sampleSetTeaser: 'Ein Zelt mit vier Bierbänken.',
        },
        inventoryLendingBlocks: {
            title: 'Ausleih-Sperrzeiten',
            subtitle: 'Zeiträume festlegen, in denen keine Ausrüstung verliehen werden kann.',
            whatIs: 'Was sind Sperrzeiten?',
            whatIsText: 'Eine Sperrzeit ist ein Zeitraum, in dem du keine Ausrüstung ausleihen kannst oder möchtest - zum Beispiel weil ihr die Ausrüstung selbst braucht.',
            whatIsText2: 'Andere Wachen sehen dann beim Erstellen einer Anfrage, dass ihr in diesem Zeitraum nicht verleiht.',
            createTitle: 'Sperrzeit hinzufügen',
            createStep1: 'Klicke auf den Button „Sperrzeit hinzufügen".',
            createStep2: 'Wähle einen Zeitraum und optional einen Grund.',
            createStep3: 'Wähle die Inventare. Bei jedem legst du fest, ob alles gesperrt wird, eine Anzahl oder bestimmte Gegenstände, und bei Arten auch, welche Art.',
            listText: 'In jeder Zeile steht neben dem Inventar, was gesperrt ist: alle Gegenstände, eine Art, eine Anzahl oder die gesperrten Gegenstände. Ist eine Anzahl größer als das, was gerade da ist, steht zum Beispiel „nimmt alle 3“ dabei. Die Sperre nimmt dann alles, was da ist.',
            dummyTitle: 'Sperrzeiten',
            badgeTitle: 'Anzeige-Badges',
            badgeFullText: 'Ein orangener Badge zeigt an, dass die gesamte Wache gesperrt ist.',
            badgeInventoryText: 'Blaue Badges zeigen einzelne gesperrte Inventare an.',
            tip: 'Erstelle Sperrzeiten rechtzeitig, damit Anfragen für diesen Zeitraum gar nicht erst gestellt werden.',
        },
        inventoryLendingProduct: {
            title: 'Ausrüstung einer Partnerwache',
            subtitle: 'Ein Angebot im Detail, mit Arten, Einzelstücken und Kalender.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du ein Angebot einer Partnerwache genau an. Oben stehen Foto, Wache, Entfernung und die Beschreibung, die die Wache geschrieben hat.',
            whereText: 'Darunter steht, wo die Ausrüstung liegt. Über „Karte öffnen“ findest du den Weg. Wann und wo ihr abholt, klärt ihr später in den Nachrichten der Anfrage.',
            howTo: 'Wie lege ich etwas in die Anfrageliste?',
            kindsText: 'Bei „Arten“ steht, wie viele Stück jeder Art frei sind. Wähle mit Minus und Plus die Anzahl und klicke auf „In die Anfrageliste“.',
            piecesText: 'Bei „Einzelstücke“ ist jedes Stück etwas anderes, zum Beispiel ein Spiel. Du legst es einzeln in die Anfrageliste. Ein Klick auf das Stück zeigt sein Foto, seine Beschreibung und einen eigenen Kalender.',
            valuesText: 'Unter einer Art und einem Einzelstück stehen die Angaben, die die Wache teilt, etwa „Länge: 2 m, 2,2 m“. Bei einer Art sind es die Werte ihrer Stücke, die häufigsten zuerst. Unterscheiden sich die Stücke einer Art darin, stehen sie einzeln unter der Art, und du kannst genau eines in die Anfrageliste legen.',
            cartText: 'Liegt schon etwas dieser Wache in der Anfrageliste, zeigt ein Hinweis neben der Wache das an. So gehen mehrere Dinge in einer Anfrage an dieselbe Wache.',
            exampleTitle: 'So sieht die Seite aus',
            calendarTitle: 'Der Kalender',
            calendarText: 'Der Kalender zeigt für jeden Tag des Monats, wie viel frei ist. Grün heißt alles frei, gelb teilweise frei, grau nichts frei. Gestreifte Tage sind gesperrt.',
            calendarPick: 'Klicke auf einen ersten und einen letzten Tag. Dann gilt dieser Zeitraum für die ganze Ausleihe und die Zahlen passen sich an.',
            setsTitle: 'Sets',
            setsText: 'Ein Set ist Ausrüstung, die die Wache zusammen verleiht, zum Beispiel zwei Funkgeräte mit einem Spiel für den Abend. Du siehst, was in einem Set steckt und wie viele ganze Sets frei sind. Im Kalender hat jedes Set eine eigene Zeile.',
            setsCartText: 'Ein Set legst du als Ganzes in die Anfrageliste. Was schon darin liegt, wird abgezogen: Liegen dort zwei Funkgeräte, passen weniger Sets dazu. Kommst du über die Kachel eines Sets, ist es hier markiert.',
            tip: 'Ohne gewählte Tage zählen die Zahlen für heute. Die Tage kannst du auch erst in der Anfrageliste festlegen.',
            sampleStation: 'FF Nordstadt',
            sampleProduct: 'Spiele und Funk',
            sampleDescription: 'Brettspiele für Jugendabende und Funkgeräte für Übungen.',
            sampleKind: 'Handfunkgerät',
            samplePiece: 'Die Siedler von Catan',
            samplePieceTaken: 'Carcassonne',
            sampleSet: 'Spieleabend mit Funk',
        },
        inventoryLendingCart: {
            title: 'Anfrageliste',
            subtitle: 'Alles sammeln, was ihr bei Partnerwachen ausleihen wollt.',
            whatIs: 'Was ist die Anfrageliste?',
            whatIsText: 'In der Anfrageliste sammelst du Ausrüstung von Partnerwachen. Beim Senden wird daraus eine Anfrage je Wache.',
            sharedText: 'Alle, die bei euch Ausrüstung anfragen dürfen, nutzen dieselbe Anfrageliste. Was jemand hineinlegt, sehen alle anderen auch.',
            howTo: 'Wie sende ich die Anfrageliste?',
            linesText: 'Die Zeilen sind nach Wache sortiert. Bei einer Anzahl stellst du mit Minus und Plus ein, wie viele du brauchst. Mit dem Papierkorb nimmst du eine Zeile heraus.',
            checkText: 'Beim Öffnen und nach jeder Änderung der Tage wird bei jeder Wache geprüft, ob noch alles frei ist, und ebenso, wenn du nach mehr als einer Minute zur Seite zurückkommst. Eine geänderte Anzahl rechnet die Seite mit dem zuletzt geprüften Stand nach, und beim Senden wird ohnehin noch einmal geprüft. Eine rote Zeile zeigt, was fehlt, zum Beispiel „Nur 2 von 3 frei“. Passe sie an oder nimm sie heraus.',
            sendText: 'Hast du im Katalog schon Tage gewählt, stehen sie hier bereits. Sonst wähle den ersten Tag und, wenn es länger dauert, den letzten; ohne letzten Tag gilt die Anfrage für einen Tag. Schreib einen Anlass dazu. Die Notiz bekommt jede Wache als erste Nachricht. Dann klicke auf „Anfrage senden“.',
            setText: 'Ein Set steht als eigene Zeile in der Liste, mit „Set, angefragt werden seine Teile“ darunter. Beim Senden wird es zu seinen Teilen, zusammengezählt mit Zeilen derselben Art. Die erste Nachricht der Anfrage beginnt mit den Sets, etwa „2x Zeltpaket“, danach folgt die Notiz. „Erneut ausleihen“ holt später die Teile zurück, nicht das Set.',
            exampleTitle: 'So sieht die Anfrageliste aus',
            againTitle: 'Erneut ausleihen',
            againText: 'Auf einer beantworteten Anfrage eurer Wache gibt es „Erneut ausleihen“. Damit kommen ihre Zeilen wieder in die Anfrageliste. Was die Wache nicht mehr anbietet, bleibt draußen und wird genannt.',
            tip: 'Ist eine Wache gerade nicht erreichbar, wird ihre Zeile rot markiert. Gesendet wird erst, wenn sie wieder erreichbar ist oder ihre Zeilen herausgenommen sind.',
            sampleStation: 'FF Nordstadt',
            sampleInventory: 'Funk',
            sampleKind: 'Handfunkgerät',
            sampleGames: 'Spiele',
            samplePiece: 'Die Siedler von Catan',
            sampleSet: 'Funkkoffer',
            sampleOccasion: 'Zeltlager der Jugendfeuerwehr',
        },
        inventoryLendingShares: {
            title: 'Ausleih-Angebot',
            subtitle: 'Was eure Wache ihren Partnerwachen zur Ausleihe anbietet.',
            whatIs: 'Was ist das Angebot?',
            whatIsText: 'Eine Partnerwache sieht nichts von eurer Ausrüstung, solange ihr sie nicht anbietet. Angeboten wird ein ganzes Inventar, eine Art darin oder ein einzelner Gegenstand, allen Partnerwachen oder nur bestimmten.',
            whatIsText2: 'Auf dieser Seite steht alles, was ihr gesagt habt: was angeboten ist und was ihr wieder herausgenommen habt. Jede Zeile zeigt das Foto des Angebots, sonst sein Symbol, so wie es auch die Partnerwachen sehen.',
            narrowestTitle: 'Der engste Eintrag entscheidet',
            narrowestText: 'Für einen Gegenstand zählt der engste Eintrag, der existiert:',
            narrowestItem: 'Gibt es einen Eintrag für den Gegenstand selbst, gilt dieser.',
            narrowestArt: 'Sonst gilt der Eintrag für seine Art.',
            narrowestInventory: 'Sonst gilt der Eintrag für sein Inventar.',
            narrowestNone: 'Gibt es keinen, ist der Gegenstand nicht angeboten.',
            narrowestPartner: 'Deshalb reicht es, ein Inventar anzubieten und die guten Funkgeräte darin als Art zurückzuhalten. Ein Eintrag, der nur bestimmte Partnerwachen nennt, schlägt den Eintrag darüber ebenfalls: für alle anderen Wachen ist der Gegenstand damit nicht angeboten.',
            whereTitle: 'Wo ihr es einstellt',
            whereText: 'Auf der Seite eines Inventars und auf der Seite eines Gegenstands steht der Kasten „Ausleihe an Partner" mit dem aktuellen Stand und einem Button zum Ändern. Für eine Art steht der Button in der Liste der Arten, beim Bearbeiten des Inventars.',
            whereText2: 'Dafür wird die Berechtigung zum Verwalten der Ausleihe gebraucht.',
            capabilityTitle: 'Ausleihe pro Partnerwache',
            capabilityText: 'Über allem steht die Partnerschaft selbst. Ist die Ausleihe für eine Partnerwache abgeschaltet, sieht diese Wache nichts, egal was hier eingetragen ist.',
            runningTitle: 'Laufende Anfragen',
            runningText: 'Nehmt ihr ein Angebot zurück, findet die Partnerwache die Ausrüstung nicht mehr und kann nichts Neues anfragen. Eine bereits genehmigte Anfrage läuft aber zu Ende, samt Zuteilung und Übergabe.',
            emptyTitle: 'Was die andere Seite sieht',
            emptyText: 'Findet eine Partnerwache nichts, nennt die Antwort nur eine von zwei Lagen und nie mehr:',
            emptyNothingShared: 'Es wird derzeit nichts mit ihrer Wache geteilt.',
            emptyNothingFree: 'Es wird etwas geteilt, aber im gewählten Zeitraum ist nichts frei.',
            tip: 'Welche Inventare ihr zurückhaltet, erfährt die andere Wache nie. Genau dafür ist das Angebot da.',
        },
        lendingBlocksCreate: {
            title: 'Sperrzeit erstellen',
            subtitle: 'Einen Zeitraum für Inventare, Arten, eine Anzahl oder bestimmte Gegenstände sperren.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Hier erstellst du eine neue Sperrzeit.',
            howTo: 'So erstellst du eine Sperrzeit',
            step1: 'Wähle das Start- und Enddatum.',
            step2: 'Gib optional einen Grund an.',
            step3: 'Füge Inventare hinzu oder lasse es leer, um alles zu sperren.',
            dateTitle: 'Zeitraum und Grund',
            dateText: 'Wähle oben den Zeitraum und gib optional einen Grund an.',
            scopeTitle: 'Bereich festlegen',
            scopeText: 'Füge Inventare über das Dropdown hinzu. Ohne Inventare wird alles gesperrt. Bei jedem Inventar wählst du: alles, eine Anzahl, egal welche, oder bestimmte Gegenstände. Alles und eine Anzahl lassen sich auf eine Art beschränken, zum Beispiel vier der guten Funkgeräte.',
            actionsTitle: 'Speichern',
            actionsText: 'Klicke auf Speichern, um die Sperrzeit zu erstellen.',
            tip: 'Du kannst mehrere Inventare gleichzeitig sperren.',
        },
        inventoryLendingRequest: {
            returnTitle: 'Rückgabe prüfen',
            returnText: 'Kommt verliehene Ausrüstung zurück, klickt die verleihende Wache auf „Rückgabe prüfen“. Für jedes Stück wählst du „In Ordnung“, „Beschädigt“ oder „Fehlt“ und schreibst bei Bedarf dazu, was aufgefallen ist.',
            returnMissing: 'Fehlende Stücke werden als verloren eingetragen. Beschädigte Stücke kommen wieder ins Regal und werden mit deiner Notiz als beschädigt gemeldet. Bis jemand sie als repariert meldet, werden sie weder ausgegeben noch verliehen, und unter Inventar → Beschädigt stehen sie mit der Notiz. Das Ergebnis geht als Nachricht an die andere Wache, damit beide Seiten dasselbe sehen.',
            sampleDamage: 'Leine gerissen',
            remindTitle: 'Erinnern',
            remindText: 'Ist der letzte Tag vorbei und die Ausrüstung noch nicht zurück, erinnert „Erinnern“ die andere Wache mit einer Nachricht. Einen Tag nach dem letzten Tag geht so eine Erinnerung auch von selbst raus, einmal.',
            againTitle: 'Erneut ausleihen',
            againText: 'Bei einer beantworteten Anfrage eurer Wache legt „Erneut ausleihen“ ihre Zeilen wieder in die Anfrageliste.',
            title: 'Ausleih-Anfrage',
            subtitle: 'Eine einzelne Ausleih-Anfrage einsehen und bearbeiten.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du alle Details einer einzelnen Ausleih-Anfrage: welche Ausrüstung, welcher Zeitraum, welche Wache und den aktuellen Status.',
            actionsTitle: 'Was kann ich tun?',
            actionApprove: 'Annehmen - Du stimmst der Anfrage zu. Die Ausrüstung wird für diesen Zeitraum reserviert.',
            actionDecline: 'Ablehnen - Du lehnst die Anfrage ab. Die andere Wache wird benachrichtigt. Die anfragende Wache kann ihre Anfrage bis zur Übergabe mit „Zurückziehen“ selbst zurücknehmen. Ist die Ausrüstung übergeben, geht es nur noch über „Rückgabe prüfen“ weiter.',
            actionLent: 'Als verliehen markieren - Du bestätigst, dass die Ausrüstung übergeben wurde.',
            actionReturned: 'Rückgabe prüfen - Die verleihende Wache trägt ein, dass die Ausrüstung zurückgekommen ist, und wie.',
            chatTitle: 'Chat',
            chatText: 'Ihr könnt direkt in der Anfrage miteinander schreiben - z.B. um Abholung zu koordinieren oder Fragen zu klären.',
            dummyTitle: 'Anfrage: Rettungsring',
            statusApproved: 'Genehmigt',
            statusReturned: 'Zurückgegeben',
            colStation: 'Wache',
            colItem: 'Gegenstand',
            colFrom: 'Von',
            colTo: 'Bis',
            tip: 'Nutze den Chat, um mit der anderen Wache in Kontakt zu bleiben - so gibt es keine Missverständnisse.',
        },
        attendanceNew: {
            title: 'Neue Anwesenheit',
            subtitle: 'Eine Anwesenheitserfassung starten.',
            howTo: 'Wie starte ich eine Anwesenheit?',
            howToText: 'Hier startest du eine neue Anwesenheitserfassung - zum Beispiel für einen Übungsabend oder einen Termin.',
            fromEventTitle: 'Aus Termin erstellen',
            fromEventText: 'Wenn es heute Termine gibt, werden sie oben angezeigt. Klicke auf den Termin, um direkt eine Anwesenheit für diesen Termin zu starten.',
            fromTemplateTitle: 'Aus Vorlage erstellen',
            fromTemplateText: 'Du kannst auch eine Anwesenheitsvorlage wählen (z.B. „Übungsabend"). Die Vorlage bestimmt, '
                + 'welche Mitgliedstypen und Gruppen erwartet werden und welche Felder erfasst werden. Im nächsten Schritt '
                + 'sind ihre Mitgliedstypen und Gruppen vorausgewählt: Du kannst sie so übernehmen oder für diese eine '
                + 'Liste ändern, ohne dass sich die Vorlage ändert.',
            whatATileSaysTitle: 'Was eine Kachel verrät',
            whatATileSaysText: 'Jede Vorlage zeigt auf ihrer Kachel, wen sie einträgt und wonach sie fragt. So musst '
                + 'du nicht aus dem Gedächtnis entscheiden, welche Vorlage die Felder für den Bericht mitbringt oder '
                + 'welche die Jugendgruppe erwartet. Eine Vorlage, die niemanden einträgt, zeigt das ebenfalls.',
            emptyTitle: 'Ohne passende Vorlage starten',
            emptyText: 'Passt keine Vorlage zu den Leuten, die heute da sind, wähle „Leere Anwesenheit". Früher '
                + 'musste dafür eine leere Vorlage angelegt und für immer behalten werden; das ist nicht mehr nötig.',
            audienceTitle: 'Wer eingetragen wird',
            audienceText: 'Im zweiten Schritt wählst du Mitgliedstypen und Gruppen. Beides ergänzt sich: Wer einem '
                + 'davon entspricht, steht auf der Liste, und wer beidem entspricht, steht genau einmal darauf. Die '
                + 'Liste braucht außerdem Felder, deshalb wählst du eine Vorlage, deren Felder übernommen werden. '
                + 'Die Liste merkt sich deine Auswahl: Auch beim späteren Abgleich mit dem Termin und im PDF-Export '
                + 'zählen die gewählten Mitgliedstypen und Gruppen, nicht die der Vorlage.',
            timesTitle: 'Zeitraum festlegen',
            timesText: 'Nach der Auswahl der Vorlage fragt Ember, wann die Erfassung läuft. Beginn und Ende sind mit '
                + 'der aktuellen Zeit und der Dauer der letzten Erfassung dieser Vorlage vorbelegt, du kannst beide '
                + 'aber frei setzen. Da beide Felder ein Datum tragen, lässt sich auch ein Zeltlager über mehrere '
                + 'Tage erfassen, ganz ohne Termin.',
            tip: 'Vorlagen erstellst du unter „Wache verwalten" → „Anwesenheits-Konfiguration".',
        },
        attendancePast: {
            title: 'Vergangene Anwesenheiten',
            subtitle: 'Frühere Anwesenheitserfassungen einsehen.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du alle vergangenen Anwesenheitserfassungen als Liste, die neuesten zuerst. Jeder Eintrag zeigt:',
            searchTitle: 'Suchen und weitere laden',
            searchText: 'Das Suchfeld über der Liste findet Anwesenheiten nach ihrem Titel oder dem Namen ihrer Vorlage. Die Liste zeigt 25 Einträge, „Ältere laden“ holt die nächsten. Auch die Schnellsuche findet vergangene Anwesenheiten, sobald du etwas eintippst.',
            entryTitle: 'Den Titel der Anwesenheit.',
            entryCounts: 'Die Anzahl der Anwesenden, Abwesenden und Abgemeldeten.',
            detailTitle: 'Details öffnen',
            detailText: 'Klicke auf eine Anwesenheit, um die Details zu sehen. Dort kannst du Einträge bearbeiten, Mitglieder hinzufügen und die Anwesenheit als PDF exportieren.',
            tip: 'Nutze den PDF-Export, um Anwesenheitslisten für die Dokumentation auszudrucken.',
        },
        attendanceSession: {
            openEventText: 'Gehört der Bogen zu einem Termin, führt „Termin öffnen" zurück zu genau dem Tag, den der Bogen abdeckt. Bei einem wöchentlichen Termin landest du damit auf dem richtigen Datum und nicht auf dem ersten der Reihe. Der Eintrag bleibt auch, wenn der Bogen geschlossen ist.',
            title: 'Anwesenheit erfassen',
            subtitle: 'Eine einzelne Anwesenheitssitzung bearbeiten.',
            howTo: 'So erfasst du die Anwesenheit',
            howToText: 'Auf dieser Seite siehst du alle erwarteten Mitglieder und deren Status. Für jedes Mitglied wählst du:',
            statusPresent: 'Anwesend - Das Mitglied ist da.',
            statusAbsent: 'Abwesend - Das Mitglied ist nicht da.',
            statusDeclined: 'Abgemeldet - Das Mitglied nimmt nicht teil.',
            statusOpen: 'Offen - Noch nicht geprüft.',
            checkModeTitle: 'Prüfmodus',
            checkModeText: 'Klicke auf Anwesenheit prüfen, um in den Prüfmodus zu wechseln. Hier gehst du Mitglied für Mitglied durch und markierst den Status - wie ein Namensaufruf. '
                + 'Durchlaufen werden alle offenen Namen, auch die, zu denen noch nichts eingetragen ist; der Eintrag entsteht erst, wenn du den Status setzt.',
            expectedTitle: 'Wer auf der Liste steht',
            expectedText: 'Erwartet wird, wer einem der Mitgliedstypen oder einer der Gruppen angehört, die beim Starten des Bogens gewählt waren. '
                + 'Wurde dort nichts geändert, sind das die Mitgliedstypen und Gruppen der Vorlage. Die Liste zeigt erst jede Gruppe, dann je Mitgliedstyp alle, die keine Gruppe schon zeigt, und zuletzt alle Übrigen. '
                + 'Wen der Termin ansprechen darf, spielt dafür keine Rolle: Zu- und Absagen zum Termin bestimmen nur, was neben einem Namen steht, nicht wer auf der Liste erscheint.',
            missingEntryTitle: 'Namen ohne Eintrag',
            missingEntryText: 'Wer erst nach dem Anlegen des Bogens in eine erwartete Gruppe gekommen ist oder einen erwarteten Mitgliedstyp bekommen hat, steht auf der Liste, hat aber noch keine Zeile. '
                + 'Die Statusknöpfe stehen trotzdem an der Zeile: Beim ersten Druck entsteht der Eintrag und bekommt sofort den gewählten Status.',
            beforeJoiningText: 'Liegt das Beitrittsdatum eines Mitglieds nach dem Termin, steht dort statt der Knöpfe "Noch nicht beigetreten". '
                + 'Diese Person war an dem Termin noch nicht dabei und kann deshalb auch nicht nachgetragen werden. Ist kein Beitrittsdatum hinterlegt, gilt keine Einschränkung.',
            notesTitle: 'Hinweise zum Mitglied',
            notesText: 'Neben jedem Namen steht, was für dieses Mitglied noch offen ist: ein laufender Tausch mit dem, worauf gerade gewartet wird, eine Fundsache, die noch abgeholt werden muss, und ein Geburtstag der letzten sechs Tage. '
                + 'Die Hinweise stehen sowohl in der Schnellprüfung als auch in der Liste aller Anwesenheiten, denn genau dann steht die Person vor dir. '
                + 'In der Schnellprüfung steht der Geburtstag beim Namen, alles zu Erledigende unter den Knöpfen, damit die Statusknöpfe bei jedem Mitglied an derselben Stelle bleiben.',
            notesActionsText: 'Zwei davon lassen sich direkt erledigen: Bei einem Vorgang trägt der Button den Namen des Schritts, den du gerade erledigst, samt Teil und Größe. '
                + 'Angezeigt werden nur Schritte, bei denen das Mitglied beteiligt ist; ist das Mitglied selbst am Zug, steht der Schritt da, ohne Button. '
                + 'Mit dem Papierkorb entfernst du einen Tausch, solange noch nichts den Besitzer gewechselt hat. Ist schon ein Teil bewegt worden, fehlt der Papierkorb, und du brichst den Tausch auf seiner eigenen Seite ab. '
                + 'Eine Fundsache wird mit "Übergeben" ausgehändigt und verschwindet damit aus der Liste.',
            notesRightsText: 'Angezeigt wird nur, wofür du auch sonst die Rechte hast: Tauschvorgänge brauchen Leserechte auf das Inventar, das Weiterbewegen zusätzlich das Recht für Tauschvorgänge, Fundsachen das Recht zur Verwaltung des Fundbüros. '
                + 'Der Geburtstag folgt der Sichtbarkeit des Profilfelds. Wer nichts davon hat, sieht die Anwesenheitsliste unverändert.',
            frozenTitle: 'Abgeschlossene Anwesenheiten',
            frozenText: 'Ein Bogen lässt sich nur eine begrenzte Zeit nach seinem Termin bearbeiten, standardmäßig sieben Tage. '
                + 'Danach ist er abgeschlossen: Status, Zeiten, Felder und neue Namen sind gesperrt, Lesen und Exportieren bleiben möglich.',
            frozenManagerText: 'Wer Anwesenheiten verwaltet, kann einen abgeschlossenen Bogen über "Wieder öffnen" erneut für dieselbe Zeitspanne freigeben oder ihn über das Aktionen-Menü vorzeitig abschließen. '
                + 'Wie lange die Frist läuft, legt der Betreiber der Instanz fest.',
            addMemberTitle: 'Mitglieder hinzufügen',
            addMemberText: 'Wenn jemand unerwartet erscheint, kannst du über Mitglied hinzufügen zusätzliche Personen zur Sitzung hinzufügen.',
            syncExportTitle: 'Synchronisieren & Export',
            sync: 'Synchronisieren - Aktualisiert die Mitgliederliste aus dem Termin (z.B. nach neuen Anmeldungen). Der Punkt steht im Menü mit den drei Punkten.',
            export: 'PDF Export - Erstellt ein PDF der Anwesenheitsliste. Solange noch etwas zu prüfen ist, steht der Punkt im Menü mit den drei Punkten, danach als Button daneben. Wer die Wache inzwischen verlassen hat, steht nicht mehr auf dem Blatt und zählt nicht mit.',
            signingTitle: 'Liste zum Unterschreiben drucken',
            signingText: 'Beim Export fragt Ember, wie das Blatt aussehen soll. Damit wird aus der Anwesenheitsliste ein Blatt, '
                + 'das vor Ort unterschrieben wird:',
            signingColumn: 'Zum Unterschreiben: Jede Zeile bekommt ein Feld für die Unterschrift. Der in Ember erfasste Status steht dann nur auf dem Blatt, wenn „Status mit ausgeben“ eingeschaltet ist.',
            signingStatus: 'Status mit ausgeben: nur beim Blatt zum Unterschreiben. Jede Zeile zeigt dann zusätzlich den in Ember erfassten Status, und oben steht die Anzahl je Status.',
            signingTitleField: 'Titel des Dokuments: frei überschreibbar. Lässt du ihn leer, wird eine Linie gedruckt, auf die der Titel von Hand geschrieben wird.',
            signingBlankRows: 'Leerzeilen: zusätzliche nummerierte Zeilen für alle, die nicht auf der Liste stehen.',
            signingInstanceUrl: 'Adresse der Instanz: nur für dieses Dokument ein- oder ausblenden. Die Voreinstellung steht in den Einstellungen der Wache.',
            toolbarTitle: 'Werkzeugleiste',
            toolbarText: 'Oben stehen der Weg zurück und die eine Aktion, für die du gekommen bist. Alles Weitere - Export, Synchronisieren und das Löschen der Erfassung - liegt im Menü mit den drei Punkten daneben.',
            headerTitle: 'Sitzungskopf bearbeiten',
            headerText: 'Titel, Beginn und Ende änderst du direkt im Kopf des Bogens, auch dann, wenn der Bogen zu '
                + 'einem Termin gehört. Beide Zeiten tragen ihr Datum, ein Bogen darf also über mehrere Tage laufen. '
                + 'Weicht er vom Termin ab, wird dessen Zeitraum daneben angezeigt und lässt sich mit einem Klick '
                + 'wieder übernehmen.',
            countedHoursTitle: 'Gewertete Stunden',
            countedHoursText: 'Zählen die Stunden für eine Vergütung, ist die reine Uhrzeit nicht immer die Zahl, die '
                + 'zählt: Ein Zeltlager von Freitagabend bis Sonntagnachmittag sind keine 46 Arbeitsstunden. Im Feld '
                + '„Gewertete Stunden" legst du fest, was eine volle Anwesenheit auf diesem Bogen wert ist. Der '
                + 'Zeitraum bleibt unverändert, nur die Summe im Bericht ändert sich.',
            timeRulesTitle: 'Vor- und Nachbereitung',
            timeRulesText: 'Unter den Zeiten steht zugeklappt, welche Regeln für Vor- und Nachbereitung dieser Bogen aus '
                + 'seiner Vorlage übernommen hat. Klappst du sie auf, siehst du die Regeln. Darfst du den Bogen bearbeiten und '
                + 'ist er nicht abgeschlossen, kannst du sie dort für diesen einen Termin ändern, ohne die Vorlage oder andere Bögen zu berühren.',
            timeRulesPersonText: 'Bei jeder anwesenden Person, für die eine Regel gilt, stehen ihre Minuten unter dem Namen. '
                + 'Wer den Bogen bearbeiten darf, sieht dort den Schalter „Nicht gemacht“: Hat die Person an diesem Abend nicht '
                + 'vorbereitet oder aufgeräumt, zählt dann nur ihre Anwesenheit, und „Doch gemacht“ nimmt das zurück.',
            countedHoursShareText: 'Wer nur einen Teil der Zeit da war, bekommt seinen Anteil: Bei vier Stunden, die '
                + 'als drei gewertet werden, erhält eine halbe Anwesenheit anderthalb Stunden. Bleibt das Feld leer, '
                + 'entscheiden wie bisher Beginn und Ende.',
            summaryTitle: 'Statusübersicht', memberEntryTitle: 'Mitglieder und Zeiten',
            memberEntryText: 'Bei anwesenden Mitgliedern erscheinen Felder für Kommen und Gehen. Blass '
                + 'dargestellt stehen dort die Zeiten der Sitzung: so lange niemand etwas anderes einträgt, '
                + 'gilt die Person als von Anfang bis Ende da. Gespeichert wird nur, was du selbst änderst.',
            checkModeExampleTitle: 'So sieht der Prüfmodus aus',
            fieldsTitle: 'Benutzerdefinierte Felder', fieldsText: 'Eigene Felder der Vorlage erscheinen als zusätzlicher Bereich.',
            tip: 'Nutze den Prüfmodus, um schnell alle Mitglieder einzeln durchzugehen.',
        },
        attendanceReport: {
            title: 'Anwesenheitsbericht',
            subtitle: 'Auswertungen und Exporte der Anwesenheit.',
            whatIs: 'Was ist der Anwesenheitsbericht?',
            whatIsText: 'Der Bericht zeigt dir eine Zusammenfassung der Anwesenheit über einen bestimmten Zeitraum. Du kannst sehen, wer wie oft da war.',
            filtersTitle: 'Filter',
            filtersText: 'Du kannst nach Mitgliedstypen und Gruppen filtern.',
            filterExampleTitle: 'So sehen die Filter aus',
            presetsTitle: 'Gespeicherte Vorlagen', presetsText: 'Häufig genutzte Filter kannst du als Vorlage speichern.',
            tableTitle: 'Ergebnistabelle',
            filterPeriod: 'Zeitraum - Jahr, Monat oder Kalenderwoche.',
            filterRounding: 'Rundung - Wie Stunden gerundet werden.',
            countedTitle: 'Bögen mit gewerteten Stunden',
            countedText: 'Trägt ein Bogen gewertete Stunden, steht das neben seinem Zeitraum, und die Stunden in '
                + 'seiner Tabelle folgen dieser Zahl statt der Uhrzeit. Läuft ein Bogen über mehrere Tage, stehen '
                + 'beide Daten am Bogen und jede Kommen- und Gehen-Zeit trägt ihren Tag. Ein Bogen zählt in dem '
                + 'Monat, in dem er beginnt, auch wenn er in den nächsten hineinläuft.',
            extraTimeTitle: 'Vor- und Nachbereitung',
            extraTimeText: 'Minuten für Vor- und Nachbereitung kommen zur Anwesenheit dazu, bevor gerundet wird, auch bei '
                + 'Bögen mit gewerteten Stunden. In der Vorschau und im PDF steht neben dem Namen, wie viele Minuten es waren. '
                + 'Lädst du den Bericht als CSV-Datei herunter, eine Tabelle für Excel, bekommt jede Person zwei eigene Spalten '
                + 'mit ihren Minuten.',
            previewTitle: 'Vorschau & PDF',
            previewText: 'Klicke auf Vorschau, um den Bericht anzuzeigen. Mit PDF exportieren erstellst du eine druckfertige Version.',
            previewSave: 'Du kannst häufig genutzte Filtereinstellungen als Vorlage speichern und später wiederverwenden.',
            tip: 'Diese Seite ist nur für Nutzer mit der Export-Berechtigung sichtbar.',
        },
        eventsUpcoming: {
            title: 'Termine',
            subtitle: 'Kommende Termine und Anmeldung.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du alle kommenden Termine deiner Wache - Übungsabende, Feste, Ausflüge und mehr. Ganz oben stehen die Termine für heute.',
            registrationTitle: 'Termine mit Anmeldung',
            registrationText: 'Manche Termine erfordern eine Anmeldung. Das siehst du am Hinweis „Anmeldung erforderlich". Klicke auf Anmelden, um dich anzumelden, oder auf Abmelden, wenn du keine Zeit hast. Dann erinnert dich Ember nicht mehr daran, dass die Anmeldung bald schließt. Richtet sich die Anmeldung nur an einen Teil der Wache, steht am Termin, für wen sie offen ist - fehlt dir der Anmelden-Knopf, gehörst du schlicht nicht zu denen, die sich anmelden dürfen, das ist kein Fehler.',
            statusPending: 'Offen - Du hast dich angemeldet, die Anmeldung wird noch geprüft.',
            statusAccepted: 'Bestätigt - Deine Anmeldung wurde bestätigt.',
            statusDenied: 'Abgelehnt - Deine Anmeldung wurde abgelehnt.',
            statusDeclined: 'Abgemeldet - Du hast abgesagt oder deinen Platz zurückgegeben. Solange die Anmeldung offen ist, kannst du dich wieder anmelden.',
            asMemberManager: 'Als Erziehungsberechtigter',
            asMemberManagerText: 'Du kannst dich nicht nur selbst anmelden, sondern auch die von dir verwalteten Mitglieder. Klicke auf „Anmelden": es öffnet sich ein Fenster, in dem du ankreuzt, für wen die Anmeldung gilt. Alle sind vorausgewählt, weil für den ganzen Haushalt zu antworten der Normalfall ist. Beim Absagen läuft es genauso.',
            declineTitle: 'Abmelden',
            declineText: 'Wenn du nicht kommen kannst, klicke auf Abmelden. So wissen die Verwalter Bescheid, und bei Terminen mit Anmeldung bekommst du keine Erinnerungen an den Anmeldeschluss mehr. Termine von Partnerwachen nehmen nur Anmeldungen an.',
            tabsTitle: 'Kommend und Vergangen',
            tabsText: 'Die Liste hat zwei Reiter. "Kommend" zeigt die nächsten Termine, "Vergangen" die zurückliegenden, das Neueste zuerst. Ein wiederkehrender Termin steht mit jedem einzelnen Datum in der Liste, auf beiden Reitern. Vergangene Termine kannst du ansehen, aber nicht mehr beantworten.',
            calendarText: 'Der Kalender ist kein Reiter: er zeigt wie bisher beide Richtungen und bleibt, wo er ist.',
            filterTitle: 'Filter',
            filterText: 'Oben auf der Seite kannst du Termine filtern. Nutze die Suche, wähle eine Kategorie, grenze den Zeitraum mit von und bis ein oder aktiviere „Handlungsbedarf", um nur Termine mit offener Anmeldung zu sehen. Reiter, Suche und Zeitraum stehen in der Adresse: Du kannst den Link kopieren und später genau diese Ansicht wieder öffnen.',
            federatedTitle: 'Termine anderer Wachen',
            federatedText: 'Wenn deine Wache mit anderen Wachen verbunden ist, siehst du auch deren öffentliche Termine. Du kannst dich dort ebenfalls anmelden.',
            tip: 'Melde dich rechtzeitig an, damit die Planung stimmt. Du wirst per Benachrichtigung informiert, wenn neue Termine erstellt werden.',
        },
        eventsRegistrations: {
            title: 'Anmeldungen',
            subtitle: 'Offene Anmeldungen prüfen und bestätigen.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du alle offenen Anmeldungen für Termine, die eine Bestätigung erfordern. Die Anmeldungen sind nach Terminen gruppiert. Klicke auf einen Termin, um die einzelnen Anmeldungen zu sehen.',
            badgeTitle: 'Badge in der Seitenleiste',
            badgeText: 'Die rote Zahl neben „Anmeldungen" zeigt an, wie viele offene Anmeldungen es gibt. Eine Anmeldung zu einer Terminreihe zählt dabei einmal, nicht für jeden ihrer Termine.',
            eventGroupsTitle: 'Terminreihen',
            eventGroupsText: 'Anmeldungen zu Terminreihen stehen im Abschnitt „Terminreihen“, einmal je Terminreihe mit der Zahl der offenen. Eine solche Anmeldung gilt für alle gewählten Termine und wird auf der Seite der Terminreihe bestätigt oder abgelehnt, nicht hier und nicht an einem einzelnen Termin.',
            fairnessTitle: 'Fairness-System',
            fairnessText: 'Wenn du einen Termin aufklappst, siehst du für jedes Mitglied einen Fairness-Score. Mitglieder, die bisher oft abgelehnt wurden, haben einen höheren Score und sollten bevorzugt werden.',
            deadlineTitle: 'Abgelaufene Fristen',
            deadlineText: 'Termine, deren Anmeldeschluss vorbei ist, werden rot hervorgehoben. Prüfe diese zuerst.',
            queueTitle: 'Nachrückliste',
            queueText: 'Hat ein Termin begrenzte Plätze, steht oben, wie viele Plätze belegt sind. Offene Anmeldungen setzt du mit „Auf die Nachrückliste setzen" auf die Liste. Darunter steht die Nachrückliste in ihrer Reihenfolge. Mit den Pfeilen änderst du sie, und „Nachrücken" gibt einer Person sofort einen Platz.',
            tip: 'Diese Seite ist nur für Nutzer mit der Termin-Verwaltung sichtbar.',
        },
        formsBuilder: {
            title: 'Umfrage erstellen',
            subtitle: 'Schritt für Schritt eine neue Umfrage anlegen.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Auf dieser Seite erstellst du eine neue Umfrage oder bearbeitest eine bestehende. Du legst Titel, Beschreibung und Einstellungen fest und fügst dann Fragen hinzu.',
            metadataTitle: 'Umfrage-Einstellungen',
            metadataText: 'Oben gibst du der Umfrage einen Titel und optional eine Beschreibung. Du kannst ein Start- und Enddatum festlegen - außerhalb dieses Zeitraums kann niemand antworten. Mit „Fragen mischen" werden die Fragen jeder Seite bei jedem Aufruf zufällig sortiert, die Seiten selbst bleiben in ihrer Reihenfolge. „Antworten bearbeitbar" erlaubt es Mitgliedern, ihre Antworten nachträglich zu ändern.',
            questionsTitle: 'Fragen bearbeiten',
            questionsText: 'Jede Frage zeigt ihren Typ, ihren Fragetext, ihre Optionen und den Schalter „Pflichtfeld". Alles Weitere steckt im Menü mit den drei Punkten oben rechts: eine Beschreibung hinzufügen, die Einstellungen des Fragetyps, Duplizieren, nach oben oder unten, auf eine andere Seite verschieben und Löschen. Eine Einstellung, die du dort geändert hast, steht als kleines Etikett unter dem Fragetext. Ein Klick darauf öffnet das Menü wieder.',
            addQuestionsTitle: 'Fragen hinzufügen',
            addQuestionsText: 'Am Ende jeder Seite steht „Frage hinzufügen". Darüber wählst du den Typ, und die neue Frage landet genau auf dieser Seite.',
            typesTitle: 'Fragetypen im Detail',
            typesIntro: 'Jeder Fragetyp hat eigene Einstellungen. Hier erfährst du, was die einzelnen Typen können:',
            typeChoiceText: 'Die Auswahl-Frage zeigt eine Liste von Antwortmöglichkeiten. Die Mitglieder wählen eine oder mehrere Optionen aus. Die Antwortmöglichkeiten trägst du einzeln ein, eine pro Zeile; mit den Pfeilen änderst du ihre Reihenfolge. Umsortieren und Umbenennen ändert nichts an Antworten, die schon gegeben wurden. Entfernst du eine Option, die schon jemand gewählt hat, fragt Ember beim Speichern vorher nach.',
            typeChoiceMulti: 'Mehrfachauswahl - Erlaubt das Ankreuzen mehrerer Optionen statt nur einer.',
            typeChoiceDropdown: 'Dropdown - Zeigt die Optionen als Aufklappmenü statt als Liste. Nur für Einzelauswahl.',
            typeChoiceOther: 'Sonstige Option - Fügt ein Textfeld hinzu, in das Mitglieder eine eigene Antwort schreiben können.',
            typeChoiceLimit: 'Begrenzung (bei Mehrfachauswahl) - Du kannst festlegen, ob genau N, höchstens N oder mindestens N Optionen gewählt werden müssen.',
            typeChoiceShuffle: 'Optionen mischen - Die Reihenfolge der Antworten wird bei jedem Aufruf zufällig sortiert.',
            typeTextText: 'Die Text-Frage bietet ein Eingabefeld für eine freie Textantwort.',
            typeTextLong: 'Langantwort - Macht aus dem einzeiligen Feld ein mehrzeiliges Textfeld für längere Antworten.',
            typeRatingText: 'Die Bewertungs-Frage zeigt eine Skala, auf der Mitglieder eine Zahl wählen (z.B. 1–5 Sterne).',
            typeRatingScale: 'Skala - Legt fest, wie viele Stufen die Bewertung hat (2 bis 10).',
            typeRatingIcon: 'Symbol - Wähle zwischen Stern, Zahl, Herz oder Daumen hoch als Darstellung.',
            typeDateText: 'Die Datums-Frage zeigt einen Kalender, aus dem ein Datum gewählt wird. Keine weiteren Einstellungen nötig.',
            typeRankingText: 'Die Rangfolge-Frage zeigt eine Liste von Elementen, die per Pfeiltasten in die gewünschte Reihenfolge gebracht werden.',
            typeRankingShuffle: 'Elemente mischen - Die Startreihenfolge wird zufällig sortiert, damit kein Element bevorzugt wird.',
            typeLikertText: 'Die Likert-Skala zeigt eine Tabelle. Jede Zeile ist eine Aussage, jede Spalte ein Wert auf der Skala. Mitglieder bewerten jede Aussage einzeln.',
            typeLikertStatements: 'Aussagen - Die Zeilen der Tabelle. Jede Aussage wird einzeln bewertet.',
            typeLikertScale: 'Skala Min/Max - Legt den Wertebereich fest (z.B. 1–5 oder 1–10).',
            typeLikertShuffle: 'Aussagen mischen - Die Reihenfolge der Aussagen wird zufällig sortiert.',
            restrictionsTitle: 'Einschränkungen festlegen',
            restrictionsText: 'Im Bereich „Einschränkungen" wählst du aus, wer die Umfrage ausfüllen darf. Du kannst nach Rollen, Gruppen und Tags filtern. Wenn du nichts auswählst, ist die Umfrage für alle sichtbar. Ausgewählte Einschränkungen werden farbig hervorgehoben.',
            restrictionsMemberText: 'Du kannst auch einzelne Mitglieder auswählen, die die Umfrage ausfüllen dürfen. So kannst du eine Umfrage gezielt an bestimmte Personen schicken.',
            saveTitle: 'Speichern und Veröffentlichen',
            saveText: 'Klicke auf „Speichern", um die Umfrage als Entwurf zu speichern. Entwürfe sind nur für dich sichtbar. Erst wenn du sie über die Umfrage-Übersicht veröffentlichst, können Mitglieder sie ausfüllen.',
            tip: 'Du kannst eine Umfrage nach dem Speichern jederzeit bearbeiten, solange sie noch ein Entwurf ist. Nach der Veröffentlichung sind Änderungen an den Fragen weiterhin möglich.',
        },
        formsPages: {
            pagesTitle: 'Seiten',
            pagesText: 'Mit „Seite hinzufügen" teilst du die Umfrage in Seiten auf. Jede Seite kann einen eigenen Titel und eine Beschreibung haben. Wer ausfüllt, sieht immer eine Seite und kommt mit „Weiter" zur nächsten. Eine Umfrage mit nur einer Seite sieht aus wie bisher.',
            afterTitle: 'Nach dieser Seite',
            afterText: 'Am Ende jeder Seite legst du fest, wie es weitergeht: mit der nächsten Seite, mit einer bestimmten Seite weiter unten, oder die Umfrage wird abgesendet. Eine Seite kann nur zu einer Seite weiter unten führen, so läuft niemand im Kreis.',
            branchTitle: 'Eine Antwort entscheidet',
            branchText: 'Eine Auswahlfrage mit nur einer Antwort kann bestimmen, welche Seite als Nächstes kommt. Wähle unter „Nach dieser Seite" die Frage aus und lege für jede Option eine Seite fest. Optionen, die auf „Wie nach dieser Seite" stehen, gehen den normalen Weg.',
            unreachedText: 'Führt kein Weg mehr zu einer Seite, steht bei ihr „Kein Weg führt hierher". Ihre Fragen würde dann niemand sehen.',
            dragTitle: 'Verschieben',
            dragText: 'Fragen ziehst du an ihrem Griff links oben an eine andere Stelle, auch auf eine andere Seite. Seiten ziehst du genauso an ihrem Griff. Mit der Tastatur geht es über „Nach oben" und „Nach unten" im Menü der Frage.',
            previewTitle: 'Vorschau',
            previewText: 'Mit dem Schalter „Vorschau" siehst du die Umfrage so, wie sie ausgefüllt wird, auch mit Änderungen, die noch nicht gespeichert sind. Oben steht der Weg, den du bisher genommen hast. So findest du eine Antwort, die auf die falsche Seite führt, bevor jemand antwortet. In der Vorschau wird nichts gespeichert.',
            duplicateTitle: 'Duplizieren',
            duplicateText: '„Frage duplizieren" im Menü einer Frage setzt eine Kopie direkt darunter. Eine ganze Umfrage kopierst du in der Übersicht über „Duplizieren".',
            completionTitle: 'Nach dem Absenden',
            completionText: 'Unter „Nach dem Absenden" schreibst du eine eigene Nachricht, zum Beispiel „Danke, bis Samstag!", und kannst einen Link anhängen, etwa zum Termin. Ohne eigene Nachricht erscheint der übliche Dank.',
            publicTitle: 'Seiten auf öffentlichen Seiten',
            publicText: 'Auch Kontaktformulare und Umfragen für Besucher können Seiten haben und Antworten entscheiden lassen, wie es weitergeht. Besucher, die in ihrem Browser Speicher für Funktionen erlaubt haben, können auf demselben Gerät später dort weitermachen, wo sie aufgehört haben. Ihre Antworten verlassen das Gerät erst beim Absenden.',
            unsavedTitle: 'Nichts geht verloren',
            unsavedText: 'Die Fragen werden erst mit „Speichern" übernommen. Verlässt du den Editor vorher, fragt Ember nach. Öffnest du ihn später wieder, bietet Ember die ungespeicherten Fragen an: weitermachen oder verwerfen.',
            dummyBranchQuestion: 'Kommst du mit?',
            dummyBranchYes: 'Ja',
            dummyBranchNo: 'Nein',
        },
        formsFill: {
            title: 'Umfrage ausfüllen',
            subtitle: 'Deine Antworten eingeben und absenden.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Auf dieser Seite füllst du eine Umfrage aus. Du siehst den Titel und die Beschreibung der Umfrage sowie alle Fragen, die du beantworten sollst.',
            questionsTitle: 'Verschiedene Fragetypen',
            questionsText: 'Umfragen können verschiedene Arten von Fragen enthalten:',
            typeChoice: 'Auswahl - Wähle eine oder mehrere Optionen aus einer Liste oder einem Dropdown.',
            typeText: 'Text - Schreib eine kurze oder lange Textantwort.',
            typeRating: 'Bewertung - Klicke auf Sterne oder andere Symbole, um eine Zahl auszuwählen.',
            typeDate: 'Datum - Wähle ein Datum aus einem Kalender.',
            typeRanking: 'Rangfolge - Bringe Elemente mit den Pfeilen in die richtige Reihenfolge.',
            typeLikert: 'Likert-Skala - Bewerte mehrere Aussagen in einer Tabelle.',
            memberManagerTitle: 'Als Erziehungsberechtigter',
            memberManagerText: 'Wenn du ein Erziehungsberechtigter bist, kannst du die Umfrage auch für deine verwalteten Mitglieder ausfüllen. Öffnest du sie in der Liste bei einem Mitglied, ist es oben schon ausgewählt. Mit dem Dropdown wechselst du zu einer anderen Person.',
            submitTitle: 'Absenden',
            submitText: 'Wenn du alle Fragen beantwortet hast, klicke auf „Absenden". Pflichtfragen sind mit einem roten Stern markiert - diese musst du ausfüllen, bevor du weitergehen oder absenden kannst. Stimmt etwas nicht, springt die Umfrage auf die Seite mit dem Fehler und markiert die Frage. Danach siehst du eine Bestätigung, manchmal mit einer eigenen Nachricht und einem Link. Falls die Umfrage bearbeitbar ist, kannst du deine Antworten dort noch ändern.',
            pagesTitle: 'Umfragen mit mehreren Seiten',
            pagesText: 'Manche Umfragen haben mehrere Seiten. Mit „Weiter" und „Zurück" gehst du vor und zurück, der Balken oben zeigt, wie weit du bist. Je nachdem, was du antwortest, kann eine Seite übersprungen werden.',
            continueTitle: 'Später weitermachen',
            continueText: 'Was du ausgefüllt hast, wird bei jedem „Weiter" und beim Verlassen der Seite gespeichert. Öffnest du die Umfrage wieder, auch auf einem anderen Gerät, machst du dort weiter, wo du aufgehört hast. Mit „Von vorn beginnen" fängst du neu an. Solange du nicht absendest, zählt nichts davon als Antwort, und sehen können es nur du und wer sich um dich kümmert. Endet die Umfrage, wird das Gespeicherte verworfen.',
            tip: 'Du musst alle Pflichtfragen ausfüllen, bevor du absenden kannst. Pflichtfragen erkennst du am roten Stern neben der Frage.',
            dummyChoiceOption1: 'Übungen',
            dummyChoiceOption2: 'Gemeinschaft',
            dummyRatingQuestion: 'Wie zufrieden bist du insgesamt?',
            dummyDateQuestion: 'Wann hast du angefangen?',
        },
        formsAnalytics: {
            title: 'Umfrage-Auswertung',
            subtitle: 'Ergebnisse und Antworten auswerten.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du alle Antworten auf eine Umfrage. Du kannst die Ergebnisse als Diagramme sehen oder einzelne Antworten durchblättern.',
            chartsTitle: 'Diagramme',
            chartsText: 'Im Tab „Diagramme" siehst du für jede Frage ein passendes Diagramm - zum Beispiel ein Balkendiagramm für Auswahlfragen oder ein Kreisdiagramm für Bewertungen. So erkennst du auf einen Blick, wie die Mitglieder geantwortet haben.',
            responsesTitle: 'Einzelantworten',
            responsesText: 'Im Tab „Einzelantworten" kannst du die Antworten einer Person nach der anderen durchblättern. Nutze die Vor- und Zurück-Buttons, um zwischen den Antworten zu wechseln.',
            exportTitle: 'Export',
            exportText: 'Mit dem Export-Button kannst du die Ergebnisse als CSV-Datei herunterladen. Eine CSV-Datei ist eine Tabelle, die du mit Excel oder Google Sheets öffnen kannst.',
            reachedTitle: 'Gezeigt und beantwortet',
            reachedText: 'Hat eine Umfrage mehrere Wege, sehen nicht alle jede Frage. Dann steht bei der Frage zum Beispiel „4 Antworten, gezeigt 5 von 12". Eine Frage, die kaum beantwortet wurde, wurde vielleicht nur selten gezeigt.',
            exportPathText: 'Bei Umfragen mit mehreren Seiten hat der Export eine Spalte „Weg" mit den Seiten, die jemand gesehen hat. Ein leeres Feld zu einer Frage auf einer anderen Seite heißt dann: nicht gezeigt, nicht vergessen. Antworten stehen im Export immer mit dem Text der Option.',
            exportFieldsText: 'Im Export-Dialog wählst du aus, welche Fragen und welche Profilfelder in der Tabelle enthalten sein sollen. So bekommst du genau die Daten, die du brauchst. Bei internen Umfragen stehen hinter jedem Namen auch Mitgliedsart, Gruppen und Alter.',
            groupingTitle: 'Nach Mitgliedern auswerten',
            groupingText: 'Bei internen Umfragen kannst du die Ergebnisse danach aufteilen, wer geantwortet hat: nach Mitgliedsart, Gruppe, Tag, Alter oder einem Profilfeld. Jede Gruppe bekommt eine eigene Farbe, und die Balken zeigen, wie viel Prozent ihrer Antworten auf eine Möglichkeit fallen.',
            groupingFilterText: 'Mit dem Filter zählst du nur bestimmte Mitglieder, zum Beispiel nur die Jugend oder nur Mitglieder zwischen 14 und 17. Bei Gruppen und Tags wählst du, ob jemand in einer davon sein muss oder in allen.',
            groupingCompareText: 'Unter „Nur diese vergleichen" wählst du zwei oder mehr Gruppen aus, dann stehen genau diese nebeneinander. Beim Alter trägst du ein, wo eine neue Altersgruppe beginnt.',
            dummyGroupYouth: 'Jugendfeuerwehr',
            dummyGroupActive: 'Einsatzabteilung',
            dummyGroupBoard: 'Vorstand',
            dummyTag: 'Maschinist',
            dummyQuestion: 'Was hat dir zuletzt besonders gut gefallen?',
            dummyOptionDrills: 'Übungen',
            dummyOptionCommunity: 'Gemeinschaft',
            dummyOptionTrips: 'Ausflüge',
            groupingNotesTitle: 'Gut zu wissen',
            groupingNotesText: 'Wer in mehreren Gruppen ist, zählt in jeder davon. Das Alter ist das Alter am Tag der Antwort, Gruppen und Profilangaben sind die heutigen. Die Auswahl steht in der Adresse der Seite, du kannst sie also als Lesezeichen speichern oder weitergeben.',
            tip: 'Diese Seite ist nur für Verwalter mit der Rolle „Umfragen" sichtbar.',
        },
        pagesFormsSubmissions: {
            subtitle: 'Eingehende Kontaktanfragen prüfen und bestätigen.',
            intro: {
                title: 'Was zeigt diese Seite?',
                body: 'Hier siehst du alle Kontaktanfragen, die über das Formular auf deiner Seite eingegangen sind, in der Reihenfolge ihres Eingangs. Jede Anfrage zeigt alle Antworten der Person.',
            },
            acknowledge: {
                title: 'Bestätigen',
                body: 'Mit dem Bestätigen-Button markierst du eine Anfrage als gelesen und bearbeitet. Andere Mitglieder mit Zugriff sehen sofort, wer sich um die Anfrage kümmert.',
                tip: 'Sobald jemand eine Anfrage bestätigt hat, kann sie nicht mehr „un-bestätigt" werden - so bleibt nachvollziehbar, wer welche Anfrage bearbeitet hat.',
            },
        },
        eventDetail: {
            eventGroupPart: 'Gehört ein Termin zu einer Terminreihe, steht seine Seite in einem Rahmen in der Farbe der Terminreihe. Der Balken oben nennt die Terminreihe, den Teil und ihre Tage und führt zur Terminreihe. Angemeldet wird dann bei der Terminreihe, nicht am Termin.',
            placesTitle: 'Orte auf der Karte',
            placesText: 'Hat ein Ortsfeld eine Markierung, steht hinter dem Ort der Knopf „Karte zeigen“. Er öffnet darunter eine kleine Karte, ein zweiter Klick schließt sie wieder. Unter der Karte starten Links die Navigation dorthin: Auf einem Android-Handy öffnet „Navigation starten“ die Auswahl der Navigations-Apps des Handys. Auf iPhone und Computer stehen Apple Karten und Google Maps zur Wahl. Der Link zu OpenStreetMap öffnet dieselbe Stelle als Karte.',
            linksTitle: 'Fortgeführte und herausgelöste Termine',
            linksText: 'Wurde ein wiederkehrender Termin ab einem Datum als neuer wiederkehrender Termin weitergeführt oder ein einzelner Termin aus ihm gelöst, steht das oben auf der Seite: welcher Termin fortgeführt wird, als was der wiederkehrende Termin weitergeht und welcher Tag ein eigener Termin geworden ist. Ein Klick auf den Namen öffnet den anderen Termin.',
            answeringTitle: 'An- und abmelden, auch für mehrere',
            answeringText: 'Wer nur für sich selbst antwortet, drückt auf Anmelden oder Abmelden. Wer für mehrere antwortet, etwa für sich und die eigenen Kinder, bekommt zusätzlich Für alle anmelden: dort wird angehakt, für wen die Antwort gilt. Stellt der Termin Fragen, bekommt jede angehakte Person eine eigene Kachel, denn die Antworten gehören der einzelnen Person.',
            copyTitle: 'Termin kopieren',
            copyText: 'Wer Termine anlegen darf, findet unter „Aktionen" den Eintrag „Kopieren". Er öffnet einen neuen Termin mit allem, was dieser Termin einstellt, bereit für ein neues Datum. Anmeldungen, Anwesenheit und Kommentare kommen nicht mit.',
            changingTitle: 'Antwort ändern',
            changingText: 'Solange die Anmeldung läuft, könnt ihr eure Antwort jederzeit ändern. Danach kann das nur noch, wer den Termin betreut, weil bis dahin mit der Liste geplant wurde. Wer sich erst abmeldet und später doch teilnimmt, meldet sich neu an: einen einmal freigegebenen Platz behält niemand.',
            laterQuestionTitle: 'Nachträglich gestellte Fragen',
            laterQuestionText: 'Kommt eine Pflichtfrage erst dazu, nachdem sich jemand angemeldet hat, fehlt dieser Anmeldung eine Antwort. Die betroffene Person und wer für sie antwortet bekommen einmal eine Benachrichtigung, auf der Übersicht und in der Anmeldeliste steht "Antwort erforderlich", und im Block "Deine Antwort" öffnet "Antworten aktualisieren" die Fragen erneut. Das geht auch nach Anmeldeschluss, denn die Frage ist jünger als der Anmeldeschluss.',
            reminderTitle: 'Erinnerung vor Anmeldeschluss',
            reminderText: 'Drei Tage und einen Tag vor Anmeldeschluss bekommt eine Benachrichtigung, wer sich weder an- noch abgemeldet hat, bei wiederkehrenden Terminen für jeden Termin einzeln. Sie geht an alle, die antworten dürfen, und nennt, um wessen Antwort es geht.',
            title: 'Termin-Detailansicht',
            subtitle: 'Alle Infos zu einem einzelnen Termin.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du alle Details zu einem Termin - wann er stattfindet, welche Kategorie er hat und ob du dich anmelden musst. Die Kategorie steht als Abzeichen neben dem Namen, zusammen mit der Angabe, ob der Termin einmalig ist oder sich wiederholt.',
            memberAccess: 'Du erreichst diese Seite, indem du in der Terminübersicht auf den Namen eines Termins klickst. Du siehst auch, wer sich angemeldet hat, und kannst dich selbst an- oder abmelden.',
            registrationTitle: 'Anmeldung',
            yourStatus: 'Dein Status',
            queueTitle: 'Nachrückliste',
            queueText: 'Hat ein Termin begrenzte Plätze, steht beim Termin, wie viele Plätze belegt sind. Ist er voll, heißt der Knopf „Auf die Nachrückliste". Dann siehst du deinen Platz in der Reihe. Wird ein Platz frei, rückst du von selbst nach und bekommst Bescheid.',
            queueLeaveText: 'Mit „Nachrückliste verlassen" nimmst du dich jederzeit wieder heraus. Ist der Termin vorbei und du bist nicht nachgerückt, steht dort „Keinen Platz bekommen".',
            queueManageTitle: 'Nachrückliste verwalten',
            queueManageText: 'In der Anmeldeliste steht die Nachrückliste in ihrer Reihenfolge. Mit den Pfeilen oder durch Ziehen änderst du die Reihenfolge. „Nachrücken" gibt einer Person sofort einen Platz. Offene Anmeldungen setzt du mit „Auf die Nachrückliste setzen" einzeln oder alle zusammen auf die Liste.',
            queueFullText: 'Ist der Termin voll und du bestätigst trotzdem jemanden oder meldest jemanden an, fragt Ember nach: über die Plätze hinaus bestätigen oder auf die Nachrückliste setzen.',
            badgesTitle: 'Was bedeuten die Farben?',
            badgesText: 'Je nach deinem Anmeldestatus siehst du verschiedene farbige Badges:',
            absentTitle: 'Abwesende Mitglieder',
            absentText: 'Verwalter sehen eine Liste der Mitglieder, die sich abgemeldet haben. So weiß man, wer nicht dabei ist.',
            templateTitle: 'Anwesenheitsvorlage',
            templateText: 'Wenn für diesen Termin eine Anwesenheitsvorlage hinterlegt ist, kannst du die Anwesenheit direkt von hier aus starten. Welche Vorlage das ist, steht nur bei denen, die den Termin bearbeiten dürfen: für alle anderen ist es eine Einstellung, die sie nichts angeht.',
            attendanceMenuText: 'Im Menü neben „Termin bearbeiten" liegt dafür ein Eintrag. Gibt es für diesen Tag noch keinen Bogen, heißt er „Anwesenheit erfassen" und legt einen an; gibt es schon einen, heißt er „Erfassung öffnen" und führt dorthin. Wer Anwesenheit erfassen darf, sieht außerdem den Reiter „Anwesenheit“ mit dem Bogen des gewählten Tages; an einem abgesagten Tag nur dann, wenn schon ein Bogen geführt wurde. Bei einem Termin ohne Anmeldung heißt der zweite Reiter „Abmeldungen“ und zeigt, wer abgesagt hat.',
            attendanceDayText: 'Der Eintrag gehört immer zu dem Tag, den du gerade ansiehst. Ein wöchentlicher Termin bekommt deshalb einen eigenen Bogen je Tag, und angelegt wird nur am Tag selbst.',
            announceTitle: 'Als Neuigkeit ankündigen',
            announceText: 'Im Menü neben „Termin bearbeiten" liegt „Als Neuigkeit ankündigen". Damit öffnet sich der Neuigkeiten-Editor mit einem fertigen Entwurf aus Blöcken: oben ein Terminblock mit Name, Zeit und Link, darunter die Beschreibung des Termins und ein Text mit dem, was der Terminblock nicht zeigt, etwa bis wann man sich anmelden kann, wie viele Plätze es gibt und die Angaben aus der Terminübersicht.',
            announceDateText: 'Der Terminblock zeigt genau den Tag, den du gerade ansiehst. Bei einem wöchentlichen Termin ist das wichtig, sonst weiß niemand, welcher Dienstag gemeint ist.',
            announceAudienceText: 'Ist der Termin nur für bestimmte Gruppen sichtbar, startet die Neuigkeit mit derselben Auswahl. Solange sie steht, erreicht die Neuigkeit weder Partnerwachen noch die öffentliche Seite. Das Aufheben ist ein bewusster zweiter Schritt. Einen Terminblock bekommt so ein Entwurf nicht, denn ein Terminblock zeigt nur Termine, die alle Mitglieder sehen dürfen.',
            announceSnapshotText: 'Der Terminblock bleibt immer aktuell. Die Textblöcke darunter sind dagegen eine Abschrift: Ändert sich der Termin später, ändern sie sich nicht mit, genauso wie ein gedruckter Aushang.',
            cancelTitle: 'Termin absagen',
            cancelText: 'Unter Aktionen betrifft „Diesen Termin absagen" nur den Termin, den du gerade ansiehst. Bei einem wiederkehrenden Termin bleiben alle anderen Termine bestehen. Der Termin bekommt ein rotes Banner, und wer dafür angemeldet ist, wird benachrichtigt. Die Anmeldungen bleiben erhalten.',
            cancelSeriesText: 'Soll ein wiederkehrender Termin ganz enden, wähle „Alle Termine absagen". Dann sind alle Termine abgesagt, und wer für einen kommenden Termin angemeldet ist, wird benachrichtigt. Das lässt sich nicht rückgängig machen. Ganz entfernen lässt sich ein Termin mit „Löschen“ am Ende des Menüs: Ember fragt vorher nach und löscht dann alle seine Termine mit ihren Anmeldungen. Soll nur ein Termin ausfallen, sag ihn stattdessen ab. Gehört der Termin zu einer Terminreihe, verlässt er sie dabei; die Anmeldungen zur Terminreihe bleiben für ihre anderen Termine bestehen.',
            restoreText: 'Einen einzeln abgesagten Termin holst du mit „Termin wiederherstellen" zurück, solange er noch bevorsteht. Wer angemeldet war, ist sofort wieder dabei und bekommt Bescheid.',
            cancelAutomaticText: 'Hat der Termin eine Mindestanzahl, prüft Ember jeden Termin einzeln. Kommen bis zur eingestellten Zahl von Tagen vorher zu wenige Zusagen zusammen, wird nur dieser Termin abgesagt. Einen so abgesagten Termin, den du wiederherstellst, sagt Ember nicht noch einmal ab.',
            attachmentsTitle: 'Dateien zum Termin',
            attachmentsText: 'Gibt der Termin Dateien mit, stehen sie unter den Angaben, jede mit ihrer Größe und einer Schaltfläche zum Herunterladen. Du siehst nur die Dateien, die für dich gedacht sind: eine interne Datei trägt ein Abzeichen „Intern" und erscheint nur bei den Leuten, die den Termin durchführen.',
            attachmentsGroupText: 'Gehört der Termin zu einer Terminreihe, stehen deren Dateien zuerst und tragen das Zeichen „Terminreihe“. Genauso stehen die Dokumente zum Mitbringen der Terminreihe vor denen des Termins.',
            documentsToBringTitle: 'Mitzubringende Dokumente',
            documentsToBringText: 'Verlangt der Termin Dokumente, etwa eine Einverständniserklärung, nennt er sie unter „Mitzubringende Dokumente". Sobald du oder eines deiner Kinder angemeldet ist, gibt es dort für jede angemeldete Person eine eigene Kachel mit ihrem Namen. Darunter steht jedes Dokument mit den Knöpfen „Herunterladen“, „Hochladen“ und, wo es Unterschriftsfelder hat, „Online unterschreiben“, und darunter, wie es steht. Am einfachsten ist „Online unterschreiben“: Es öffnet die Unterschrift für alle Felder dieses Dokuments, die du für die Person unterschreiben kannst, in einem Durchgang. Wer die Anmeldungen verwaltet, sieht zusätzlich eine Kachel je Dokument und darunter für jedes Dokument den Bereich „Dokumente der Teilnehmenden".',
            feeTitle: 'Teilnahmebeitrag',
            feeText: 'Wird für den Termin ein Beitrag verlangt, siehst du hier deinen Beitrag und die deiner Kinder, mit '
                + 'Stand und Zahlcode. Wer die Bücher des Kontos liest, sieht jede Zahlungsaufforderung mit der Zahl der '
                + 'Bezahlten; wer den Termin bearbeiten darf und die Bücher eines Kontos führt, verlangt hier einen Beitrag. '
                + 'Wer die Anmeldungen bearbeitet, sieht bei jeder Zusage ein Zeichen: bezahlt, teilweise bezahlt, offen oder '
                + 'erlassen, ohne Beträge. In der Tabellenansicht steht es in der Spalte „Beitrag“. Gehört der Termin zu einer '
                + 'Terminreihe, steht der Beitrag jedes Termins auch auf der Seite der Terminreihe.',
            feeBudgetText: 'Unter „Budget“ steht das Budget, das der Termin nutzt, mit Plan und Stand, soweit du das Budget '
                + 'einsiehst. Wer Termine bearbeitet, wählt es dort. Termine einer Terminreihe ohne eigenes Budget nutzen das der Reihe.',
            feePartnersText: 'Mitglieder von Partnerorganisationen zahlen nicht selbst: Ihre Organisation erhält über ihre '
                + 'angenommenen Anmeldungen eine Sammelrechnung und rechnet mit ihren Familien selbst ab. Unter '
                + '„Anmeldungen von Partnerorganisationen“ steht jede Anmeldung je Beitrag und Partnerorganisation, '
                + 'noch nicht abgerechnet oder mit dem Stand ihrer Sammelrechnung. Wer die Bücher des Topfs des Beitrags '
                + 'führt, stellt mit „Sammelrechnung stellen“ eine Rechnung mit einer Position je Anmeldung zum Betrag des '
                + 'Beitrags, beides vorher änderbar. Die Partnerorganisation kommt dabei unter ihrem Namen ins Adressbuch. '
                + 'Spätere Anmeldungen kommen auf eine weitere Sammelrechnung; wer sich nach der Abrechnung abmeldet, steht '
                + 'als „Abgerechnet, abgemeldet“ da, und der Kassenwart klärt das von Hand. Wer die Anmeldungen bearbeitet, '
                + 'sieht den Stand auch bei jeder Anmeldung einer Partnerorganisation, ohne Beträge.',
            documentsToBringDownloadText: '„Herunterladen" füllt das Dokument mit den Daten der Person und des Termins aus und legt es zusätzlich bei ihren Dokumenten ab. Drucke es aus, unterschreibe es und bring es zum Termin mit. Ändert die Wache die Vorlage, wird beim nächsten Herunterladen ein neues Dokument erstellt.',
            documentsToBringScanText: 'Statt das Papier mitzubringen, kannst du das unterschriebene Exemplar einscannen oder fotografieren und mit „Hochladen“ einreichen, für dich selbst und für jedes deiner Kinder. Danach bestätigt eine Meldung, dass der Scan angekommen ist. Dafür brauchst du kein Recht zum Hochladen von Dokumenten. Der Scan wird bei den Dokumenten der Person abgelegt und steht auf „Scan eingereicht, wartet auf Bestätigung", bis die Terminverwaltung ihn prüft. Solange er wartet, fragt niemand nach der Online-Unterschrift für dieses Dokument und es kommen keine Erinnerungen. Solange er wartet, heißt der Knopf „Ersetzen“: Ein neuer Scan ersetzt den wartenden. Mit „Scan zurückziehen“ wird ein wartender Scan entfernt, und die Unterschriften werden wieder angefragt. Ein bestätigter Scan lässt sich nicht mehr ersetzen.',
            documentsToBringPartnersText: 'Ist der Termin mit Partnerwachen geteilt, bekommen auch deren angemeldete Mitglieder eine Kachel, mit dem Namen ihrer Wache. Sie unterschreiben bei ihrer eigenen Wache, das versiegelte Exemplar kommt hierher zurück und lässt sich mit „Herunterladen" speichern. „Wird bei der Partnerwache unterschrieben" heißt, dass die Partnerwache das Dokument übernommen hat. „Unterschrift fehlt" heißt, dass die Partnerwache nicht unterschreiben kann, etwa mit einer älteren Version von Ember; die Anmeldung gilt trotzdem, und mit „Papierexemplar bestätigen" lässt sich ein unterschriebenes Papierexemplar bestätigen.',
            documentsToBringWithdrawText: 'Eine Unterschrift lässt sich mit „Unterschrift widerrufen" zurücknehmen, auf der Terminseite oder beim Dokument unter „Meine Dokumente", wahlweise mit einem Grund. Das gilt auch für eine Unterschrift, die auf Papier bestätigt wurde. Das unterschriebene Dokument bleibt als Nachweis erhalten; bei einer Online-Unterschrift wird der Widerruf in einer neuen versiegelten Fassung vermerkt, bei einer auf Papier bestätigten beim Dokument, und ein neuer Scan lässt sich danach wieder hochladen. Bei einem Termin mit Anmeldung wird die Unterschrift neu angefragt, und die Anmeldung trägt den Hinweis „Vereinbarung widerrufen", bis neu unterschrieben ist. Wer den Termin betreut, wird benachrichtigt.',
            documentsToBringSigningText: 'Hat ein mitzubringendes Dokument Unterschriftsfelder, etwa für die teilnehmende Person und eine erziehungsberechtigte Person, wird es bei der Anmeldung gleich für die angemeldete Person erstellt, und die Unterschriften werden angefragt. Die Anmeldung endet dann auf einem Schritt „Dokumente unterschreiben": mit „Jetzt unterschreiben" alle Unterschriften in einem Durchgang erledigen, ein Dokument mit „Herunterladen" erst lesen oder zum Unterschreiben von Hand ausdrucken, das unterschriebene Exemplar als Scan hochladen oder „Später". Offene Unterschriften stehen danach bei den Aufgaben und unter „Mitzubringende Dokumente". Ein Feld für jemand anderen, etwa die zweite erziehungsberechtigte Person, wird bei dieser Person angefragt.',
            documentsToBringPartnersChangesText: 'Widerruft ein Mitglied einer Partnerwache seine Unterschrift, kommt auch der Widerruf versiegelt hierher zurück. Das Dokument steht dann auf „Zurückgezogen", das unterschriebene Exemplar bleibt erhalten, die Anmeldung trägt den Hinweis „Unterschrift bei der Partnerwache widerrufen", und wer den Termin betreut, wird benachrichtigt. Kommt nach den Anmeldungen ein Dokument hinzu, erfahren die Partnerwachen davon und fragen ihre schon angemeldeten Mitglieder für die kommenden Tage danach. Fällt ein Dokument weg, ziehen sie die offenen Unterschriften dafür zurück. Ist eine Partnerwache gerade nicht erreichbar, wird es später noch einmal versucht.',
            documentsToBringAgreementText: 'Bei einem Termin ohne Anmeldung fragt niemand nach der Unterschrift. Hat eines seiner Dokumente Unterschriftsfelder für dich oder dein Kind, steht dort „Online unterschreiben": Das Dokument wird für die Person erstellt, und du kommst gleich zur Unterschrift. Die Unterschrift gilt als Zusage. Hattest du für diesen Tag abgesagt, wird die Absage damit zurückgenommen. Wer die Anmeldungen verwaltet, sieht im Tab „Anwesenheit" unter „Zusagen per Unterschrift", wer unterschrieben hat und wer später doch abgesagt hat. Ist der Termin geteilt, unterschreiben Mitglieder von Partnerwachen auf der Terminseite bei ihrer eigenen Wache und stehen, sobald ihr unterschriebenes Exemplar hier ist, mit dem Namen ihrer Wache in derselben Liste.',
            documentsToBringSigningStatusText: 'Jedes Unterschriftsfeld zeigt seinen Stand: „Unterschrieben", „Unterschrift offen", „Auf Papier bestätigt" oder „Erlassen". Das Feld der ausstellenden Person steht für Teilnehmende und Erziehungsberechtigte als „Wird von der Wache unterschrieben" da: Darum kümmert sich die Wache, es fehlt nichts von dir. Die Terminverwaltung sieht es als offen, bis es unterschrieben ist. Bestätigt die Terminverwaltung einen Scan, gelten alle noch offenen Felder des Dokuments als auf Papier bestätigt. Wer sich wieder abmeldet, für den werden die offenen Unterschriften zurückgezogen und nicht mehr erinnert; schon Unterschriebenes bleibt erhalten.',
            documentsReviewTitle: 'Dokumente der Teilnehmenden',
            documentsReviewText: 'Wer die Anmeldungen verwaltet, findet unter den mitzubringenden Dokumenten für jedes Dokument einen Bereich „Dokumente der Teilnehmenden". Dort hat jede angemeldete Person eine Kachel. Ein Klick auf die Überschrift klappt den Bereich zu oder auf.',
            documentsReviewGroupsText: 'Die Kacheln stehen in drei Gruppen. „Zu erledigen" heißt: Du bist dran, etwa bei einem Scan zum Prüfen. „Fehlt noch" heißt: Die Person muss noch etwas tun, die Erinnerungen laufen. „Erledigt" heißt: unterschrieben, auf Papier bestätigt oder erlassen. Die Zahl in Klammern zeigt, wie viele Personen in der Gruppe sind.',
            documentsReviewOpenText: 'Am Anfang ist nur „Zu erledigen" offen, und nur wenn dort jemand steht. Ein Klick auf eine Gruppe klappt sie auf oder zu. Dein Browser merkt sich das für alle Termine, wenn du das Speichern der „Einstellungen der Ansicht" erlaubt hast.',
            documentsReviewActionsText: 'Mit „Herunterladen" speicherst du das Exemplar der Person, nach einer Online-Unterschrift die versiegelte Fassung. „Scan herunterladen" speichert einen eingereichten Scan. Kann niemand ein Feld unterschreiben, etwa weil es keine zweite erziehungsberechtigte Person gibt, steht das auf der Kachel. Wer Mitgliederdokumente bearbeiten darf, bestätigt das Feld dann auf Papier oder erlässt es. Eine widerrufene Vereinbarung steht mit Datum auf der Kachel.',
            documentsReviewSample: 'Einverständnis',
            documentsToBringScanReviewText:'Ein eingereichter Scan steht unter „Zu erledigen". Dort lässt er sich herunterladen und bestätigen („Auf Papier bestätigt") oder mit einem kurzen Grund ablehnen. Bei einer Ablehnung bekommen die Person und ihre Erziehungsberechtigten eine Benachrichtigung mit dem Grund, das Dokument ist wieder offen, und die Unterschriften werden wieder angefragt. Lädt die Terminverwaltung selbst einen Scan für jemanden hoch, gilt er sofort als bestätigt.',
            commentsTitle: 'Kommentare',
            commentsText: 'Unter dem Termin findest du einen Kommentarbereich. Hier können alle Mitglieder Fragen stellen oder Hinweise geben. Wer Termine verwaltet, bekommt zu jedem neuen Kommentar eine Benachrichtigung, nicht aber zu Antworten. Eine Antwort meldet Ember der Person, deren Kommentar beantwortet wird. Deine eigenen Kommentare kannst du ändern und löschen, und wer Termine verwaltet, kann auch die Kommentare anderer löschen.',
            notesTitle: 'Notizen',
            notesText: 'Verwalter können interne Notizen zum Termin hinterlegen. Diese sind nur für Verwalter sichtbar.',
            federationTitle: 'Anmeldungen anderer Wachen',
            federationText: 'Wenn der Termin für Partnerwachen freigegeben ist, siehst du auch Anmeldungen von Mitgliedern anderer Wachen. Unter „Föderierte Anmeldungen“ stehen neben jeder Anmeldung ihre Antworten auf die Fragen zur Anmeldung. Antworten auf Fragen, die nur die Leitung sehen soll, sieht nur, wer Termine bearbeiten darf.',
            signupListsTitle: 'Checkliste oder Umfrage aus den Anmeldungen',
            probeVisitorsTitle: 'Kommen zur Probe',
            probeVisitorsText: 'Wer die Warteliste lesen darf, sieht hier, wer von der Warteliste zu diesem Termin zur Probe eingeladen ist und ihn gewählt hat: Name, die Uhrzeit, zu der die Person da sein soll, und die Warteliste. Der Name führt zum Eintrag. Diese Personen stehen auf keiner Teilnehmerliste, denn angemeldet haben sie sich nicht. Kommt niemand, fehlt der Abschnitt.',
            signupListsSurveyText: 'Die Umfrage wird als Entwurf angelegt und ist auf genau diese Personen beschränkt. Sie erreicht niemanden, solange sie nicht veröffentlicht ist: erst die Fragen schreiben, dann veröffentlichen. Der Eintrag erscheint nur, wenn das Modul für Umfragen bei der Wache eingeschaltet ist.',
            signupListsText: 'Über dem Anmeldungen-Bereich sitzt ein Menü, das aus den Zusagen eine Checkliste oder eine Umfrage macht. Übernommen wird genau ein Termin, nämlich der, den die Seite gerade zeigt, und nur wer dort einen Platz hat. Wer sich später anmeldet, kommt nicht von selbst dazu: die Liste ist eine Momentaufnahme, und Nachzügler werden von Hand ergänzt.',
            signupListsLimitsText: 'Drei Gruppen können nicht auf die Liste, und der Dialog zeigt vorher, um wie viele es geht: Zusagen von Partnerwachen, weil diese Personen hier keine Mitglieder sind, und Personen, die die Wache inzwischen verlassen haben. Bei einem Termin ohne Anmeldung gibt es gar keine Zusagen, dort erscheint das Menü deshalb nicht. Im Verbandsbereich fehlt es ebenfalls, weil Checklisten und Umfragen der Wache gehören.',
            nextOccurrenceTitle: 'Datum-bezogene Ansicht',
            nextOccurrenceText: 'Die Detailansicht ist immer an ein konkretes Datum gebunden. Bei wiederkehrenden Terminen wird das Datum entweder aus der URL übernommen (etwa wenn du aus einer Erinnerung kommst) oder fällt auf den nächsten Termin zurück. Beginn und Ende zeigen genau diesen Tag - kein separater „Nächster Termin"-Kasten mehr nötig. Abwesenheiten beziehen sich auf dasselbe Datum.',
            tip: 'Melde dich rechtzeitig an oder sag rechtzeitig ab, damit die Planung stimmt.',
        },
        eventGroups: {
            whatIs: 'Was ist eine Terminreihe?',
            whatIsText: 'Eine Terminreihe fasst mehrere Termine zusammen, die nur gemeinsam Sinn ergeben. Du meldest dich einmal für die ganze Terminreihe an und wählst dabei die Termine, an denen du teilnimmst.',
            whatIsExample: 'Ein Beispiel ist die Jugendflamme Stufe 1: Zwei Übungstage von dreien und der Prüfungstag gehören dazu.',
            howTo: 'Wie komme ich zu einer Terminreihe?',
            howToText: 'Termine einer Terminreihe tragen in Listen und auf der Übersicht einen Rahmen in ihrer Farbe: einen Streifen am linken Rand und oben einen Balken mit dem Namen der Terminreihe, dem Teil und ihren Tagen. Im Kalender steht eine farbige Marke vor dem Namen. Auch die Seite eines solchen Termins steht in diesem Rahmen, und der Balken führt zur Terminreihe. Auch „Kommende Termine“, die Benachrichtigungen und die Übersicht offener Anmeldungen führen dorthin. Wer Termine verwaltet, legt neue Terminreihen unter Termine → Verwalten über „Neue Terminreihe“ an.',
            exampleName: 'Jugendflamme Stufe 1',
        },
        eventGroupDetail: {
            title: 'Eine Terminreihe',
            subtitle: 'Termine, Vorgaben und deine Anmeldung.',
            whatIs: 'Was steht auf der Seite?',
            whatIsText: 'Oben stehen die Beschreibung, die freien Plätze und der Anmeldeschluss. Darunter stehen die Termine, sortiert in Blöcke. Neben jedem Block steht, wie viele seiner Termine du mindestens wählen musst. Die Seite hat bis zu drei Reiter: „Informationen“ mit Beschreibung, Terminen, deiner Anmeldung, Dateien und Kommentaren, „Anmeldung“ für die Leitung mit allen Anmeldungen, „Anwesenheit“ für die Leitung mit der Anwesenheitsübersicht.',
            practice: 'Übung',
            test: 'Prüfung',
            day1: 'Samstag, Übung',
            day2: 'Sonntag, Übung',
            day3: 'Samstag, zweite Übung',
            day4: 'Sonntag, Prüfung',
            minimumText: 'Manche Terminreihen finden nur statt, wenn genug Leute mitmachen. Dann steht unter den freien Plätzen, wie viele Anmeldungen bis wann bestätigt sein müssen. Sind es zu wenige, sagt Ember die ganze Terminreihe ab und alle Angemeldeten bekommen eine Nachricht.',
            exportText: 'Mit „Anmeldungen exportieren“ nimmst du die Anmeldungen als Datei mit. Im Fenster „Export“ wählst du das Format. Als CSV-Datei steht jede Anmeldung in einer Zeile, mit ihren Antworten und einer Spalte je Termin, in der die gewählten Termine angekreuzt sind. Dazu wählst du, was zwischen den Spalten steht. Als PDF bekommst du dieselbe Liste zum Ausdrucken.',
            tableText: 'Die Anmeldungen stehen in einer Tabelle. Klicke auf eine Spaltenüberschrift, um danach zu sortieren oder zu filtern. Mit „Spalten“ blendest du Spalten ein und aus. Auf dem Handy steht jede Anmeldung auf einer eigenen Karte.',
            incompleteText: 'Die Spalte „Vollständig“ zeigt, ob einer Anmeldung noch ein Termin oder eine Antwort fehlt. Filterst du sie auf „Unvollständig“, siehst du nur noch die Anmeldungen, bei denen du nachhaken musst. Den Status filterst du genauso, etwa auf „Offen“.',
            calledOffText: 'Wird ein Termin abgesagt, verlangt der Block ihn nicht mehr. Hattest du ihn schon gewählt, zählt er trotzdem weiter. So fällt niemand wegen einer Absage durch.',
            requiredText: 'Ein Termin mit dem Zeichen „Pflicht“ muss gewählt werden. Er zählt zur Zahl des Blocks mit. Bei der Anmeldung ist er schon angehakt, und du kannst ihn nicht abwählen. Wird er abgesagt, ist er keine Pflicht mehr.',
            signUpTitle: 'Anmelden',
            signUpText: 'Klicke bei deinem Namen auf „Anmelden“. Kümmerst du dich um Kinder, steht jedes Kind in einer eigenen Zeile.',
            dialogText: 'Im Fenster wählst du die Termine und beantwortest die Fragen der Terminreihe. Solange in einem Block noch Termine fehlen oder eine Pflichtfrage offen ist, steht das in roter Schrift und du kannst nicht speichern.',
            exampleMember: 'Mara Seeger',
            exampleOther: 'Tim Becker',
            exampleWaiting: 'Lea Wolff',
            fullTitle: 'Volle Termine und Nachrückliste',
            fullText: 'Hat die Terminreihe begrenzte Plätze, steht bei jedem Termin, wie viele belegt sind. Ein voller Termin heißt im Anmeldefenster „voll“. Wählst du ihn trotzdem, wartet deine ganze Anmeldung auf der Nachrückliste, denn sie wird nie geteilt. Wähle lieber einen freien Termin, wenn es einen gibt.',
            queueText: 'Auf der Nachrückliste siehst du deinen Platz in der Reihe. Wird ein Platz frei, rückst du von selbst nach und bekommst Bescheid. Mit „Nachrückliste verlassen“ nimmst du dich wieder heraus. Ist ein Block „genau einer“, wählst du einen seiner Termine, ein anderer Haken fällt dann weg.',
            queueManageText: 'Über der Tabelle steht die Nachrückliste in ihrer Reihenfolge, auch mit Leuten von Partnerwachen. Mit den Pfeilen oder durch Ziehen änderst du sie, „Nachrücken“ gibt einer Person sofort ihre Plätze. Offene Anmeldungen setzt du mit „Auf die Nachrückliste setzen“ einzeln oder alle zusammen auf die Liste. Ist etwas voll, fragt Ember vor dem Bestätigen, ob es über die Plätze hinaus gehen soll.',
            memberFieldsTitle: 'Selbst eintragen',
            memberFieldsText: 'Nennt die Terminreihe Personen, etwa die Betreuer, und dürfen sich Mitglieder selbst eintragen, steht beim Feld „Für alle Termine eintragen“. Dann stehst du auf jedem Termin der Terminreihe und hast dort einen festen Platz. Auf der Seite eines einzelnen Termins trägst du dich nur für diesen ein oder aus: Bist du für alle eingetragen, fehlst du danach nur an diesem Termin.',
            changeTitle: 'Termine ändern oder abmelden',
            changeText: 'Mit „Termine ändern“ wählst du andere Termine, solange die Vorgaben erfüllt bleiben. Mit „Antworten ändern“ korrigierst du deine Antworten bis zum Anmeldeschluss. Mit „Abmelden“ meldest du dich von der ganzen Terminreihe ab, Termine, die schon vorbei sind, bleiben dabei, wie sie waren.',
            manageTitle: 'Für die Leitung',
            manageText: 'Wer Anmeldungen verwaltet, sieht unten alle Anmeldungen. Bestätigen und Ablehnen gilt für alle gewählten Termine auf einmal. Wer Termine leitet, kann dort auch jemanden anmelden, selbst wenn die Vorgaben nicht erfüllt sind. „Vorgaben nicht erfüllt“ zeigt das dann an.',
            partnerText: 'Ist die Terminreihe mit Partnerwachen geteilt, stehen deren Anmeldungen in einer eigenen Liste darunter und werden genauso bestätigt oder abgelehnt.',
            partnerDecidesText: 'Überlasst ihr einer Partnerwache die Entscheidung, steht bei ihren Anmeldungen „Die Partnerwache entscheidet selbst“. Bestätigen, Ablehnen, Auf die Nachrückliste setzen und Nachrücken gibt es für ihre Leute dann nicht. Die Reihenfolge der Nachrückliste änderst du weiterhin.',
            attendanceText: 'Unter „Anwesenheit“ steht für jede bestätigte Person, wie viele Termine je Block sie laut den Anwesenheitslisten besucht hat und ob alle Blöcke erfüllt sind. Jeder Block hat eine eigene Spalte. Auch diese Tabelle sortierst und filterst du über die Spaltenüberschriften, etwa auf „Offen“ in „Alles erfüllt“. Mit „Anwesenheit exportieren“ nimmst du sie als CSV-Datei oder als PDF zum Ausdrucken mit.',
            editText: 'Wer Termine bearbeiten darf, kann die Terminreihe bearbeiten, absagen oder löschen. Oben stehen wie auf der Seite eines Termins „Zurück“, „Bearbeiten“ und das Menü „Aktionen“ mit „Absagen“ und „Löschen“. Eine Absage sagt alle kommenden Termine ab und lässt sich nicht zurücknehmen. Beim Löschen bleiben die Termine als einzelne Termine bestehen.',
            materialsTitle: 'Mitzubringen und Dateien',
            signingText: 'Musst du ein Dokument der Terminreihe unterschreiben, etwa eine Einverständniserklärung, fragt Ember direkt nach der Anmeldung danach. Du unterschreibst es nur einmal, und die Unterschrift gilt für alle Termine. Du kannst auch später unterschreiben, dann findest du es bei deinen offenen Aufgaben.',
            partSigningText: 'Verlangt ein einzelner Termin ein eigenes Dokument, unterschreibst du es auf der Seite dieses Termins unter „Mitzubringen“.',
            signersText: 'Unter „Zusagen per Unterschrift“ steht, wer die Dokumente der Terminreihe schon unterschrieben hat. Jede Person steht dort einmal, egal bei welchem Termin sie unterschrieben hat.',
            materialsText: 'Unter der Übersicht steht, welche Dokumente du zu jedem Termin mitbringen sollst. Ausgefüllt findest du sie auf der Seite des einzelnen Termins. Darunter stehen die Dateien der Terminreihe zum Herunterladen.',
            tip: 'Du bekommst eine Nachricht, wenn deine Anmeldung bestätigt oder abgelehnt wird. Hast du noch nicht geantwortet, erinnert dich Ember kurz vor dem Anmeldeschluss.',
            probeVisitorsTitle: 'Kommen zur Probe',
            probeVisitorsText: 'Hier siehst du, wer von der Warteliste zu einem Termin der Terminreihe zur Probe kommt. Die Leute stehen beim Termin, den sie gewählt haben. Der Name führt zum Eintrag in der Warteliste. Ändern kannst du hier nichts, das geht in der Warteliste. Kommt niemand, fehlt der Abschnitt.',
            exampleVisitor: 'Jonas',
            exampleVisitorLast: 'Krüger',
            exampleList: 'Jugendfeuerwehr',
            notesTitle: 'Notizen',
            notesText: 'Wer Termine bearbeiten darf, kann sich hier Notizen zur Terminreihe machen, etwa wer den Schlüssel hat. Nur diese Leute sehen die Notizen.',
            commentsTitle: 'Kommentare',
            commentsText: 'Unten im Reiter „Informationen“ können alle, die die Terminreihe sehen, Fragen stellen oder Hinweise geben. Wer Termine verwaltet, bekommt zu jedem neuen Kommentar eine Nachricht, nicht aber zu Antworten. Eine Antwort meldet Ember der Person, deren Kommentar beantwortet wird. Deine eigenen Kommentare kannst du ändern und löschen. Wer Termine verwaltet, kann auch die Kommentare anderer löschen.',
            commentsPartnerText: 'Ist die Terminreihe mit Partnerwachen geteilt, schreiben deren Mitglieder in denselben Kommentarbereich.',
        },
        eventGroupNew: {
            title: 'Neue Terminreihe',
            subtitle: 'Eine Terminreihe anlegen.',
            whatIs: 'Wofür lege ich eine Terminreihe an?',
            whatIsText: 'Lege eine Terminreihe an, wenn mehrere Termine zusammengehören und die Leute sich einmal für alle anmelden sollen. Neue Terminreihen legst du unter Termine → Verwalten über „Neue Terminreihe“ an. Beim Bearbeiten eines einmaligen Termins kannst du ihn auch einer vorhandenen Terminreihe hinzufügen oder mit ihm eine neue beginnen.',
            howTo: 'So legst du eine Terminreihe an',
            step1: 'Gib der Terminreihe einen Namen. Plätze, Anmeldeschluss und Bestätigung kannst du gleich oder später festlegen.',
            step2: 'Lege die Blöcke fest. Eine neue Terminreihe hat schon einen Block, in dem ein Termin reicht.',
            step3: 'Speichere die Terminreihe. Ist die Freigabe für Partnerwachen schon gesetzt, wird sie mit demselben Speichern geteilt. Danach fügst du auf derselben Seite die Termine hinzu. Solange sie keinen Termin hat, steht sie unter Termine → Verwalten bei „Terminreihen ohne Termine“.',
            tip: 'Ein vorhandener Termin passt nur dazu, wenn er für alle gedacht ist oder für dieselben Leute wie die Terminreihe.',
            templateTitle: 'Aus Vorlage',
            templateText: 'Unter „Aus Vorlage“ wählst du eine Terminvorlage. Sie füllt Beschreibung, Kategorie, Anwesenheitsliste, Erinnerungen, Felder, Fragen, Dokumente zum Mitbringen und legt fest, wer sich anmelden darf. Felder, die nur für einen einzelnen Termin gelten, übernimmt die Terminreihe nicht, ein Hinweis nennt sie. An die Anwesenheitsliste gebundene Felder behalten ihre Bindung, wenn die Vorlage eine Anwesenheitsvorlage mitbringt. Bringt sie keine mit, bleiben diese Felder weg und stehen im selben Hinweis. Die Dateien der Vorlage werden angehängt, sobald du die Terminreihe speicherst. Eine Vorlage ergänzt, was schon im Formular steht; Felder und Fragen mit einem Namen, den es schon gibt, übernimmt sie nicht noch einmal.',
            exampleTemplate: 'Jugendflamme',
            exampleLeftOut: 'Fahrer',
        },
        eventGroupEdit: {
            title: 'Terminreihe bearbeiten',
            subtitle: 'Anmeldung, Blöcke, wer sich anmelden darf und Termine festlegen.',
            whatIs: 'Was stelle ich ein?',
            whatIsText: 'Gib der Terminreihe einen Namen und eine Beschreibung. Bei „Plätze“ legst du fest, wie viele Leute mitmachen können. Lass das Feld leer, wenn es keine Grenze gibt. Beim Anmeldeschluss endet die Anmeldung. Er ist ein fester Zeitpunkt oder eine Zeitspanne vor dem ersten Termin der Terminreihe. Eine Zeitspanne wandert mit, wenn sich der erste Termin verschiebt. Mit „Anmeldungen bestätigen“ entscheidet die Leitung über jede Anmeldung. Die Farbe markiert die Termine der Terminreihe mit einem Streifen am linken Rand; ohne eigene Farbe kommt eine aus der Palette. Unten speicherst du alles auf einmal.',
            formText: 'Alles steht in einem Formular, in derselben Reihenfolge wie bei einem Termin: Name, Kategorie, Anwesenheitsvorlage und Farbe, Felder, Beschreibung und Erinnerungen, dann Anmeldung, Blöcke, wer sich anmelden darf, Fragen, Dokumente, Dateien und die Freigabe für Partnerwachen. Gespeichert wird unten im Formular, die Termine der Terminreihe kommen darunter nach dem ersten Speichern dazu.',
            formSectionsText: 'Wie beim Termin stehen Felder, Erinnerungen, wer sich anmelden darf, Fragen, Dokumente und Dateien sowie die Partnerwachen in eingeklappten Abschnitten. Neben jedem steht in einer Zeile, was eingestellt ist. Ein Klick auf die Überschrift öffnet ihn.',
            minimumTitle: 'Mindestanzahl',
            minimumText: 'Soll die Terminreihe nur stattfinden, wenn genug Leute mitmachen, trägst du eine Mindestanzahl bestätigter Anmeldungen ein. Dazu gibst du an, wie viele Tage vor dem ersten Termin sie erreicht sein muss. Geprüft wird ab Mitternacht dieses Tages, und ein abgesagter erster Termin zählt mit. Fehlen dann noch Anmeldungen, sagt Ember die ganze Terminreihe ab und schreibt allen Angemeldeten. Anmeldungen von Partnerwachen zählen mit. Lass das Feld leer, wenn es keine Mindestanzahl gibt.',
            setsTitle: 'Blöcke',
            setsText: 'Jeder Termin gehört zu einem Block. Bei jedem Block steht, wie viele seiner Termine mindestens gewählt werden müssen. Steht dort die Zahl aller Termine, sind sie alle Pflicht. Mehr, als der Block Termine hat, lässt sich nicht neu einstellen. Ein Block ohne Termine nimmt jede Zahl, sie gilt, sobald genug Termine dazukommen. Verliert ein Block, der alle seine Termine verlangt, einen Termin (herausgenommen, verschoben oder gelöscht), verlangt er danach die übrigen. Mit den Pfeilen links änderst du die Reihenfolge.',
            audienceTitle: 'Wer sich anmelden darf und wer die Terminreihe sieht',
            audienceText: 'Hier legst du fest, wer die Terminreihe sieht und wer sich anmelden darf. Das gilt automatisch für alle Termine der Terminreihe.',
            filesTitle: 'Dokumente und Dateien',
            filesText: 'Dokumente zum Mitbringen und Dateien wie die Anfahrt legst du einmal bei der Terminreihe fest. Jeder Termin zeigt sie vor seinen eigenen, mit dem Zeichen „Terminreihe“. Ein Termin kann eigene ergänzen, die der Terminreihe aber nicht entfernen. Dateien kannst du schon bei einer neuen Terminreihe hinzufügen; sie werden angehängt, sobald du sie speicherst.',
            dateSettingsTitle: 'Kategorie, Anwesenheit und Erinnerungen',
            dateSettingsText: 'Kategorie, Anwesenheitsvorlage mit vorbelegten Feldern und Erinnerungen stellst du einmal bei der Terminreihe ein. Jeder Termin ohne eigene Einstellung nutzt sie. Änderst du sie später, gilt das sofort für diese Termine. Ein Termin kann jede Einstellung in seinem Editor überschreiben.',
            fieldsTitle: 'Felder für alle Termine',
            fieldsText: 'Felder wie Ort, Treffpunkt oder was mitzubringen ist, trägst du einmal bei der Terminreihe ein. Jeder Termin zeigt sie. Weicht ein Termin ab, überschreibst du das Feld im Termin, dann gilt dort der eigene Wert. Ein Feld kann auch Personen nennen, etwa die Betreuer. Erlaubst du dabei die Selbsteintragung, tragen sich Mitglieder für die ganze Terminreihe oder für einzelne Termine ein. Je Datum beantwortete Felder gibt es bei einer Terminreihe nicht, jeder Termin ist schon ein Datum. Ein Ortsfeld mit „Ort im Kalender“ gilt für jeden Termin der Reihe, solange der Termin keinen eigenen Ort im Kalender markiert.',
            fieldsSheetText: 'Hat die Terminreihe eine Anwesenheitsvorlage, stehen deren Felder unter den Feldern zur Übernahme bereit. Ein übernommenes Feld bleibt an das Feld der Anwesenheitsliste gebunden. Jeder Termin trägt seinen Wert dann in seine eigene Anwesenheitsliste ein. Bei einem Feld mit Personen, etwa den Ausbildern, kommen auf jede Liste die Personen, die für diesen Termin eingetragen sind. Überschreibt ein Termin das Feld mit einem eigenen Feld gleicher Art, landet dessen Wert in der Liste. Ein Termin mit einer anderen Anwesenheitsvorlage als die Terminreihe bekommt aus den gebundenen Feldern nichts, in seinem Editor steht dazu ein Hinweis. Wechselst du die Anwesenheitsvorlage der Terminreihe, verlieren die Felder ihre Bindung an die alte Liste.',
            questionsTitle: 'Fragen zur Anmeldung',
            questionsText: 'Fragen wie die T-Shirt-Größe stellst du einmal für die ganze Terminreihe. Jede Anmeldung beantwortet sie einmal, nicht für jeden Termin neu. Behält eine Frage ihren Namen, bleiben die Antworten erhalten.',
            partsTitle: 'Termine',
            partsText: 'Sobald die Terminreihe gespeichert ist, fügst du Termine hinzu. Du nimmst einen vorhandenen Termin oder legst einen neuen direkt in der Terminreihe an. Mit der Auswahl verschiebst du einen Termin in einen anderen Block.',
            requiredText: 'Mit dem Schalter „Pflicht“ muss jede Anmeldung diesen Termin wählen. Er zählt zur Mindestzahl des Blocks mit. Verlangt der Block weniger Termine, als Pflicht sind, wird die Zahl erhöht und ein Hinweis zeigt das an. Wer schon angemeldet ist, ohne den Termin zu haben, wird als unvollständig gezeigt. Ein Pflichttermin, der schon stattgefunden hat, zählt weiter: Wer sich danach anmeldet, erfüllt die Vorgaben nicht mehr und kann nur von der Leitung angemeldet werden.',
            partRulesText: 'Nur einmalige Termine können dazugehören. Ein Termin, für den sich schon Leute einzeln angemeldet haben, kann nicht dazukommen. Eigene Fragen eines Termins fallen weg, sobald er zur Terminreihe gehört.',
            tip: 'Anmeldung, Fragen und wer sich anmelden darf stellst du für die einzelnen Termine nicht am Termin ein, sondern hier an der Terminreihe.',
            setsMaximumText: 'Neben der Spalte „Termine mindestens“ steht „Termine höchstens“. Leer, als „beliebig“ angezeigt, heißt: so viele, wie man will. Steht bei einem Block 1 und 1, wählt man genau einen seiner Termine, etwa zwei gleiche Kurse an verschiedenen Tagen. Wird ein Termin zur Pflicht, steigt die Höchstzahl mit, wenn sie zu klein ist.',
            placesText: '„Plätze“ begrenzt, wie viele Personen bestätigt werden. „Plätze pro Termin“ gilt für jeden einzelnen Termin, ein Termin kann in seinem Editor eine eigene Zahl haben. Ist etwas voll, kommen weitere Anmeldungen auf die Nachrückliste. Darunter wählst du, ob nach Anmeldezeit oder nach Fairness-Punkten nachgerückt wird.',
            sharingTitle: 'Partnerwachen',
            sharingText: 'Im Abschnitt „Partnerwachen“ teilst du die Terminreihe mit allen Partnerwachen oder nur mit bestimmten. Alle Termine gehen mit, auch die, die später dazukommen.',
            sharingPlacesText: 'Darunter steht unter „Plätze für Partnerwachen“ jede Partnerwache, mit der geteilt wird. Standardmäßig entscheidet ihr über jede Anmeldung ihrer Mitglieder. Mit „Wache entscheidet selbst“ bestätigt die Partnerwache ihre Leute selbst, und mit „Auf eine Platzzahl begrenzen“ bekommt sie dafür eine feste Zahl an Plätzen. Diese Plätze gelten für die ganze Terminreihe, nicht je Termin.',
            sharingRemovedText: 'Teilst du die Terminreihe nicht mehr mit einer Partnerwache, fällt ihre Vereinbarung über die Plätze weg. Wird später wieder geteilt, entscheidet ihr zunächst wieder selbst.',
            examplePartner: 'Feuerwehr Nordstadt',
        },
        calendarFeeds: {
            title: 'Kalender-Feeds der Wache',
            subtitle: 'Termine der Wache in gemeinsamen Kalendern.',
            whatIs: 'Was ist ein Kalender-Feed der Wache?',
            whatIsText: 'Ein Kalender-Feed der Wache ist eine Kalender-Adresse, die keinem Mitglied gehört. Er eignet sich für gemeinsame Kalender wie einen Bildschirm in der Fahrzeughalle, den Kalender der Führung oder ein gemeinsames Postfach. Anders als dein eigenes Abo zeigt er keine Anmeldungen und keine Namen.',
            levelsTitle: 'Sichtbarkeit',
            levelsText: '„Öffentlich" zeigt die Termine, die auch im öffentlichen Kalender stehen. „Mitglieder" zeigt alle Termine ohne Sichtbarkeitsbeschränkung. „Alles" zeigt auch eingeschränkte Termine. Bei „Alles" sieht jeder mit der Adresse diese Termine ohne Anmeldung, deshalb ist beim Wechsel auf „Alles" vor dem Speichern eine Bestätigung nötig.',
            categoriesTitle: 'Kategorien weglassen',
            categoriesText: 'Ein Feed kann Kategorien weglassen, zum Beispiel alles außer der Jugend für den Kalender der Jugendleitung. Ohne Auswahl erscheinen alle Kategorien, Termine ohne Kategorie erscheinen immer. Eine später angelegte Kategorie erscheint im Feed, bis du sie weglässt.',
            addressTitle: 'Adresse kopieren und erneuern',
            addressText: 'Mit dem Kopier-Symbol übernimmst du die Adresse, die du im Kalender als Abo einträgst. Ist eine Adresse in falsche Hände geraten, erzeugst du eine neue: Kalender mit der alten Adresse erhalten den Feed danach nicht mehr. Unter jedem Feed steht, wann ein Kalender ihn zuletzt abgerufen hat.',
            whoTitle: 'Wer darf Feeds verwalten?',
            whoText: 'Alle mit der Berechtigung für Kalender-Feeds der Wache. Die Terminverwaltung hat sie immer, sie lässt sich aber auch einzeln vergeben.',
            tip: 'Lege für jeden Ort einen eigenen Feed an. Dann musst du beim Erneuern einer Adresse nur einen Kalender neu einrichten.',
        },
        categories: {
            title: 'Kategorien verwalten',
            subtitle: 'Kategorien für Termine verwalten.',
            whatIs: 'Was sind Kategorien?',
            whatIsText: 'Kategorien helfen, Termine zu gruppieren - z.B. Übungen, Veranstaltungen oder Wettbewerbe. Du kannst die Reihenfolge ändern und festlegen, wie viele Termine pro Kategorie angezeigt werden.',
            howTo: 'Wie benutze ich Kategorien?',
            howToText: 'Klicke auf „Kategorie erstellen", um eine neue Kategorie anzulegen. Mit den Pfeiltasten änderst du die Reihenfolge. Mit dem Stift-Symbol bearbeitest du eine Kategorie, mit dem Papierkorb löschst du sie.',
            maxShownTitle: 'Angezeigte Termine begrenzen',
            maxShownText: 'Im Bearbeitungsdialog kannst du festlegen, wie viele Termine in dieser Kategorie maximal angezeigt werden. Setze den Wert auf 0, um alle Termine zu zeigen.',
            publicTitle: 'Öffentliche Kategorien',
            publicText: 'Wenn du eine Kategorie als öffentlich markierst, sind alle Termine darin auch für Besucher ohne Login sichtbar.',
            tip: 'Setze ein Limit für angezeigte Termine, damit die Übersicht übersichtlich bleibt.',
            dummyCatA: 'Übung',
            dummyCatB: 'Wettkampf',
            dummyCatC: 'Sonstiges',
        },
        eventTemplates: {
            title: 'Termin-Vorlagen',
            subtitle: 'Wiederverwendbare Vorlagen für Termine erstellen.',
            whatIs: 'Was sind Termin-Vorlagen?',
            whatIsText: 'Vorlagen speichern häufig genutzte Einstellungen für Termine. Statt jedes Mal alles neu einzugeben, lädst du einfach eine Vorlage und die Felder werden vorausgefüllt.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke oben rechts auf „Vorlage erstellen" und gib ihr einen Namen.',
            howToStep2: 'Nach dem Anlegen öffnet sich der Editor, in dem du die Vorlage füllst.',
            howToStep3: 'Später kommst du mit dem Stift-Symbol wieder in den Editor.',
            listTitle: 'Vorlagenliste',
            listText: 'Auf der Übersicht siehst du alle Vorlagen mit Name und Titel. Mit dem Stift-Symbol bearbeitest du eine Vorlage, mit dem Papierkorb löschst du sie.',
            duplicateTitle: 'Vorlage duplizieren',
            duplicateText: 'Das Kopier-Symbol legt eine Kopie der Vorlage an: mit allen Vorgaben, Anmelderegeln, Feldern, Erinnerungen, Sichtbarkeiten, Dateien und Feld-Vorbelegungen. Die Freigabe für Partnerwachen kommt nur mit, wenn du Termine föderieren darfst. Die Kopie heißt wie das Original mit dem Zusatz „(Kopie)" und öffnet sich sofort, damit du den abweichenden Teil änderst.',
            createTitle: 'Neue Vorlage anlegen',
            createText: 'Die Schaltfläche oben rechts öffnet ein kleines Fenster. Dort brauchst du nur einen Namen - alles andere stellst du danach im Editor ein.',
            applyTitle: 'Vorlage anwenden',
            applyText: 'Beim Erstellen eines Termins kannst du oben rechts eine Vorlage laden. Alle gespeicherten Einstellungen werden dann in das Formular übernommen.',
            tip: 'Vorlagen sind besonders nützlich, wenn du regelmäßig gleichartige Termine erstellst.',
        },
        eventTemplateEdit: {
            title: 'Termin-Vorlage bearbeiten',
            subtitle: 'Alles einstellen, was eine Vorlage später vorausfüllt.',
            whatIs: 'Was ist das?',
            whatIsText: 'Hier legst du fest, was eine Vorlage in ein neues Termin-Formular einträgt: Titel, Beschreibung, Kategorie, Termintyp, Anmeldung mit ihren Regeln, eigene Felder, Erinnerungen, die Freigabe für Partnerwachen, Vorbelegungen für den Anwesenheitsbogen und Dateien.',
            sectionsText: 'Wie im Termin-Formular stehen wer sich anmelden darf, Erinnerungen, Felder, Fragen, die Freigabe für Partnerwachen sowie Dokumente und Dateien in eingeklappten Abschnitten. Neben jedem steht in einer Zeile, was die Vorlage dort einstellt. Ein Klick auf die Überschrift öffnet ihn.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Oben steht der Name der Vorlage. Ihn siehst nur du in der Vorlagenliste.',
            howToStep2: 'Darunter füllst du die Vorgaben aus, die jeder Termin aus dieser Vorlage bekommt.',
            howToStep3: 'Ganz unten speicherst du. Ohne Namen bleibt die Schaltfläche grau.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Die Blöcke stehen untereinander: Name, Vorgaben für den Termin, Anmeldung, Erinnerungen, eigene Felder, Föderation, Feld-Vorbelegung und Dateien. Ganz unten steht die Schaltfläche zum Speichern.',
            defaultsTitle: 'Vorgaben für den Termin',
            defaultsText: 'Titel, Beschreibung, Kategorie, Termintyp und Anwesenheitsvorlage werden beim Anwenden direkt übernommen.',
            signUpTitle: 'Anmeldung',
            signUpText: 'Mit dem ersten Schalter legst du fest, ob sich Mitglieder anmelden müssen. Erst dann erscheinen die übrigen Einstellungen: ob du die Anmeldungen bestätigst, einen Anmeldeschluss und die Zahl der Plätze. Die Fragen zur Anmeldung stehen immer im Formular; fügst du eine hinzu, schaltet sich die Anmeldung ein und bleibt an, solange es Fragen gibt.',
            signUpDeadlineText: 'Eine Vorlage kennt noch kein Datum. Darum gibst du den Anmeldeschluss als Zeitspanne vor dem Beginn an, in Stunden oder Tagen, genau oder um Mitternacht. Ein Termin aus der Vorlage übernimmt diese Regel, und bei wiederkehrenden Terminen gilt sie für jeden Termin einzeln.',
            signUpQueueText: 'Hat die Vorlage begrenzte Plätze, legst du darunter fest, in welcher Reihenfolge die Nachrückliste nachrückt. Termine aus dieser Vorlage starten mit dieser Reihenfolge.',
            signUpRulesText: 'Mit einer Mindestanzahl fällt der Termin aus, wenn sich bis einige Tage vorher zu wenige angemeldet haben. Negative Zahlen gibt es hier nicht.',
            audienceTitle: 'Wer sich anmelden darf und wer den Termin sieht',
            audienceText: 'Wie im Formular eines Termins ist ein Termin aus der Vorlage zunächst für alle offen. Mit „Wer sich anmelden darf“ und „Wer den Termin sehen darf“ fügst du die jeweilige Einschränkung hinzu, „Entfernen“ nimmt sie wieder weg. Beim Anwenden der Vorlage bekommt der Termin beide Angaben und lässt sich danach noch ändern.',
            shareTitle: 'Föderation',
            shareText: 'Hier legst du fest, ob Termine aus dieser Vorlage mit Partnerwachen geteilt werden: mit allen oder nur mit ausgewählten. Ändern kannst du das nur mit dem Recht, Termine zu föderieren. Ohne dieses Recht ist der Block grau.',
            fieldDefaultsTitle: 'Feld-Vorbelegung',
            fieldDefaultsText: 'Für die Felder der gewählten Anwesenheitsvorlage legst du fest, womit sie vorausgefüllt werden: mit einem festen Wert oder mit Name, Beschreibung, Beginn oder Ende des Termins. Wählst du eine andere Anwesenheitsvorlage, fallen die Vorbelegungen der alten weg.',
            filesTitle: 'Dateien',
            filesText: 'Dateien aus der Mediathek, zum Beispiel ein Laufzettel, bekommt jeder Termin aus dieser Vorlage. Du gibst ihnen einen Anzeigenamen, stellst „Intern" ein und bringst sie in Reihenfolge. Diese Änderungen gelten sofort, ohne Speichern. Die Datei selbst bleibt in der Mediathek und wird nicht kopiert.',
            notCarriedTitle: 'Was eine Vorlage nicht mitbringt',
            notCarriedText: 'Uhrzeit und Dauer, das Datum, das Ende eines wiederkehrenden Termins und Kommentare stehen in keiner Vorlage. Diese Angaben trägst du immer beim einzelnen Termin ein.',
            documentsTitle: 'Mitzubringende Dokumente',
            documentsText: 'Über dem Speichern wählst du Dokumentvorlagen „Für Termine", die jeder Termin aus dieser Vorlage von den Teilnehmenden verlangt. Ein Termin übernimmt die Liste beim Anlegen und lässt sich danach unabhängig ändern.',
            remindersTitle: 'Erinnerungen',
            remindersText: 'Eine Erinnerung legt fest, wie viele Tage vor dem Termin die Mitglieder eine Nachricht bekommen. Du kannst mehrere anlegen, zum Beispiel sieben und einen Tag vorher.',
            fieldsTitle: 'Eigene Felder',
            fieldsText: 'Eigene Felder sind Zusatzangaben wie Ort oder Treffpunkt. Für die häufigsten gibt es Schnell-Schaltflächen; alle anderen legst du selbst an und entscheidest, ob sie in der Übersicht und öffentlich sichtbar sind.',
            fromAttendanceTitle: 'Felder aus der Anwesenheitsvorlage',
            fromAttendanceText: 'Hast du oben eine Anwesenheitsvorlage gewählt, kannst du deren Felder direkt übernehmen - einzeln oder alle auf einmal. Sie kommen mit Namen, Typ und Einstellungen an und sind gleich mit dem Feld auf dem Bogen verknüpft, sodass die Antwort vom Termin später dort landet. Ein schon übernommenes Feld wird nicht noch einmal angeboten.',
            fieldValueTitle: 'Standardwert',
            fieldValueText: 'Unter jedem Feld kannst du einen Standardwert hinterlegen. Er steht schon im Formular, sobald jemand einen Termin aus der Vorlage erstellt, und lässt sich dort jederzeit überschreiben. Felder, die nach einem Mitglied fragen, bekommen keinen Standardwert.',
            fieldOrderTitle: 'Reihenfolge und Breite',
            fieldOrderText: 'Die Pfeile an einem Feld verschieben es nach oben oder unten; in dieser Reihenfolge wird später gefragt. Mit dem Schieberegler „Breite" bestimmst du, ob ein Feld ein Viertel, ein Drittel, die Hälfte, zwei Drittel, drei Viertel oder die ganze Zeile einnimmt. Die Vorschau unter der Liste zeigt, wie das Formular dadurch aussieht.',
            backTitle: 'Zurück zur Liste',
            backText: 'Der Pfeil links oben bringt dich zur Vorlagenliste zurück. Ungespeicherte Änderungen gehen dabei verloren.',
            tip: 'Fülle nur aus, was wirklich immer gleich ist. Alles andere trägst du beim einzelnen Termin ein.',
        },
        batchCreate: {
            title: 'Mehrfach-Erstellung',
            subtitle: 'Viele Termine auf einmal erstellen.',
            whatIs: 'Was ist die Mehrfach-Erstellung?',
            whatIsText: 'Damit kannst du viele gleichartige Termine auf einen Schlag erstellen - z.B. alle Übungsabende für ein halbes Jahr.',
            steps: 'Wie funktioniert es?',
            stepsText: 'Die Erstellung funktioniert in drei Schritten. Du definierst erst die Felder, dann den Zeitplan und prüfst am Ende die Tabelle.',
            step1Title: 'Schritt 1: Felder definieren',
            step1Text: 'Lege Name, Beschreibung, Kategorie und Felder fest. Du kannst auch eine bestehende Vorlage laden.',
            step2Title: 'Schritt 2: Zeitplan',
            step2Text: 'Lege fest, wann die Termine stattfinden. Dafür gibt es drei Wege: einen Zeitplan, eine CSV-Datei oder eigene Termine.',
            waysTitle: 'Drei Wege zu den Terminen',
            waysSchedule: 'Zeitplan: Wähle ein Intervall wie wöchentlich, dazu einen Zeitraum und die Uhrzeit. Ember erzeugt dann alle Termine darin.',
            waysCsv: 'CSV-Import: Eine CSV-Datei ist eine Tabelle, die du mit Excel oder Google Sheets speichern kannst. Klicke auf "CSV-Datei hochladen" und ordne die Spalten zu. Das Datumsformat erkennt Ember an allen Daten der Spalte, etwa 13/04/27 als 13. April. Passt es nicht, wählst du es selbst. Kann Ember eine Zeile nicht lesen, nennt es dir die Zeile.',
            waysManual: 'Eigene Termine: Trage jeden Termin selbst ein, mit Datum, Start- und Endzeit. Mit "Termin hinzufügen" kommt eine neue Zeile dazu, der Mülleimer entfernt eine.',
            manualExampleTitle: 'Beispiel: Eigene Termine',
            manualExampleName: 'Adventszauber Freitag 1',
            manualExampleNameLate: 'Adventszauber Freitag 2',
            step3Title: 'Schritt 3: Tabelle prüfen',
            step3Text: 'Prüfe die generierten Termine in der Tabelle. Du kannst einzelne Termine noch anpassen oder löschen.',
            tip: 'Du kannst auch eine CSV-Datei mit vorbereiteten Daten importieren, um die Felder vorzufüllen.',
            templateTitle: 'Aus einer Vorlage',
            templateText: 'Lädst du eine Vorlage, füllt sie das Formular wie bei einem einzelnen Termin, auch Plätze, Reihenfolge der Nachrückliste, Mindestanzahl und Anmeldeschluss. Darunter steht „Aus der Vorlage bekommt jeder Termin außerdem:“ mit dem, was jeder Termin mitbekommt: Erinnerungen, Fragen zur Anmeldung, Dokumente zum Mitbringen, Dateien, vorbelegte Felder der Anwesenheitsliste und die Freigabe für Partnerwachen.',
            templateLeftOutText: 'Unter „Nicht übernommen:“ steht, was nicht mitkommt, etwa die Wiederholung einer Vorlage für wiederkehrende Termine, denn hier entstehen einzelne Termine. Die Termine entstehen alle zusammen oder gar nicht: Scheitert einer, wird keiner angelegt. Danach wird jeder Termin für die Partnerwachen freigegeben; klappt das nicht, zeigt die Seite das an.',
            manualTip: 'Eine neue Zeile übernimmt Datum und Zeiten der Zeile davor. So trägst du mehrere Termine am selben Tag schnell ein.',
        },
        checklist: {
            title: 'Checklisten',
            subtitle: 'Mitglieder strukturiert abhaken.',
            detailTitle: 'Checkliste verwenden',
            detailSubtitle: 'So benutzt du die Matrixansicht.',
            detailSidebarLabel: 'Liste verwenden',
            whatIs: 'Was sind Checklisten?',
            whatIsText: 'Eine Checkliste ist eine Matrix mit Mitgliedern in den Zeilen und Ja/Nein-Fragen in den Spalten. So kannst du z. B. nachhalten, wer ein Sicherheitsbriefing erhalten und unterschrieben hat.',
            whatIsText2: 'Checklisten sind nur für Verwalter sichtbar. Mitglieder sehen sie nicht und können sich nicht selbst abhaken.',
            createTitle: 'Checkliste erstellen',
            createText: 'Klicke auf „Neue Checkliste". Vergib einen Namen, lege die Spalten an und wähle die Mitglieder über den Filter aus.',
            step1: 'Name und optionale Beschreibung eingeben.',
            step2: 'Spalten anlegen - eine Spalte pro Frage.',
            step3: 'Mitglieder per Nutzertyp, Gruppe, Tag oder einzeln auswählen - oder stattdessen einen Termin wählen.',
            step4: 'Speichern. Die Mitglieder werden eingefroren auf die Liste übernommen.',
            followsTitle: 'Liste zu einem Termin',
            followsText: 'Statt Merkmalen kann eine Liste einem einzelnen Termin folgen. Auf sie kommt dann, wer für genau diesen Termin einen Platz hat.',
            followsOccurrence: 'Es zählt ein einzelner Termin, nicht alle Termine eines wiederkehrenden Termins. Bei einem wöchentlichen Dienst wählst du das Datum mit aus.',
            followsRefresh: 'Wer sich später anmeldet, kommt beim nächsten Auffrischen dazu. Von selbst passiert das nicht.',
            followsCancel: 'Wer absagt, bleibt auf der Liste stehen und wird als nicht mehr passend gekennzeichnet. So gehen die Häkchen nicht verloren.',
            followsGuests: 'Zusagen von Partnerwachen bleiben außen vor, weil sie hier keine Mitglieder sind.',
            followsDeleted: 'Wird der Termin gelöscht, behält die Liste alle Zeilen und folgt danach nichts mehr.',
            followsSwitch: 'Über „Mitglieder bestimmen" kannst du jederzeit zwischen Merkmalen und einem Termin wechseln.',
            refreshTitle: 'Auffrischen',
            refreshText: 'Mit „Auffrischen" werden neu passende Mitglieder zur Liste hinzugefügt - bestehende Einträge und Häkchen bleiben unverändert.',
            refreshAdditive: 'Nur neue Mitglieder werden hinzugefügt.',
            refreshNoResurrect: 'Manuell entfernte Mitglieder kommen nicht zurück.',
            refreshNoRemove: 'Mitglieder, die nicht mehr passen, bleiben auf der Liste - du musst sie selbst entfernen.',
            manualTitle: 'Mitglieder von Hand verwalten',
            manualText: 'Über „Mitglieder hinzufügen" kannst du beliebige Mitglieder auf die Liste setzen, auch wenn sie nicht in den Filter passen. Zuvor entfernte Mitglieder werden so wiederhergestellt.',
            manualTip: 'Mitglieder mit dem Hinweis „Nicht im Filter" sind manuell hinzugefügt oder haben sich aus dem Filter herausbewegt.',
            exportTitle: 'Exportieren',
            exportText: 'Die Matrix lässt sich als CSV oder PDF herunterladen - beides enthält immer alle aktiven Einträge.',
            exportCsvText: 'CSV: pro Spalte zwei Felder (Haken und Notiz), gut für Tabellenkalkulationen.',
            exportPdfText: 'PDF: Querformat mit Mitgliedsnamen links, übersichtlich zum Aushängen oder Unterschreiben.',
            matrixTitle: 'Die Matrix',
            matrixText: 'Links steht der Mitgliedsname, oben die Spalten. Jede Zelle ist ein Schalter mit einer optionalen Notiz dahinter.',
            filterTitle: 'Filter und Suche',
            filterText: 'So findest du schnell die richtigen Mitglieder:',
            filterSearch: 'Mitglieds-Suche im Kopfbereich.',
            filterColumn: 'Pro Spalte: nur Abgehakte, nur Offene oder alle anzeigen.',
            filterRemoved: '„Entfernte anzeigen" blendet weiche Lösch-Einträge wieder ein.',
            bulkTitle: 'Sammelaktion pro Spalte',
            bulkText: 'Im Spaltenmenü kannst du alle sichtbaren Mitglieder gleichzeitig abhaken oder leeren - Notizen bleiben dabei erhalten.',
            bulkTip: 'Der aktive Filter steuert, welche Zeilen betroffen sind. Ohne Filter trifft die Aktion alle Mitglieder.',
            noteTitle: 'Notizen',
            noteText: 'Jede Zelle kann eine Notiz tragen. Änderungen werden mit Datum und Person mitgeschrieben.',
            feeTitle: 'Bezahlt-Spalte',
            feeText: 'Folgt die Checkliste einem Termin, für den ein Teilnahmebeitrag verlangt wird, lässt sich eine Spalte '
                + 'beim Bearbeiten mit der Zahlungsaufforderung verknüpfen. Sie hakt sich selbst ab, sobald jemand vollständig '
                + 'bezahlt hat, und lässt sich nicht von Hand abhaken. Folgt die Checkliste danach einem anderen Termin oder '
                + 'wieder ihrem Filter, gehört der Beitrag nicht mehr dazu: Die Spalte wird wieder von Hand abgehakt und zeigt ein Zeichen, dass '
                + 'sie nicht mehr mit einem Beitrag verbunden ist. Wählst du beim Bearbeiten einen neuen Beitrag oder '
                + 'speicherst sie ohne, verschwindet das Zeichen.',
            columnsTitle: 'Spalten verwalten',
            columnsText: 'Über das Drei-Punkte-Menü einer Spalte kannst du sie umbenennen, beschreiben, umsortieren oder löschen. Beim Löschen wird die Anzahl der abgehakten Zellen angezeigt.',
        },
        lostAndFound: {
            title: 'Fundbüro',
            subtitle: 'Verlorene Gegenstände melden und abholen.',
            whatIs: 'Was ist das Fundbüro?',
            whatIsText: 'Im Fundbüro werden Gegenstände gesammelt, die bei euch gefunden wurden. Wenn du etwas verloren hast, schau hier nach, ob es auftaucht. Wenn du etwas gefunden hast, kannst du es hier melden.',
            reportTitle: 'Gegenstand melden',
            reportText: 'Klicke auf „Fundgegenstand melden", um einen neuen Eintrag zu erstellen. Beschreibe den Gegenstand, gib das Funddatum an und lade optional ein Foto hoch. So können andere Mitglieder ihren Gegenstand wiederfinden.',
            photoTitle: 'Fotos vom Handy',
            photoText: 'Fotos werden im Browser verkleinert, bevor sie gesendet werden. Ein Bild direkt aus der Kamera ist damit kein Problem mehr, auch wenn es sehr groß ist.',
            photoText2: 'Schlägt nur das Bild fehl, bleibt der Eintrag trotzdem gespeichert. Du kannst das Bild dann erneut senden oder es später über „Bild nachreichen" an den Eintrag hängen. Ein zweiter Klick auf Melden legt keinen zweiten Eintrag an.',
            claimTitle: 'Gegenstand beanspruchen',
            claimText: 'Wenn du deinen Gegenstand siehst, klicke auf „Gehört mir". Die Verwaltung wird benachrichtigt und kann den Gegenstand an dich aushändigen.',
            claimForText: 'Wenn du für jemanden sorgst, kannst du im Fenster auswählen, für wen du den Gegenstand beanspruchst. Der Eintrag zeigt dann den Namen dieser Person.',
            releaseTitle: 'Anspruch zurücknehmen',
            releaseText: 'Versehentlich beansprucht? Über „Anspruch zurücknehmen" steht der Gegenstand wieder für alle bereit. Das geht für deine eigenen Ansprüche und für die der Personen, für die du sorgst.',
            managerTitle: 'Als Verwalter',
            managerText: 'Verwalter können Gegenstände löschen, jeden Anspruch zurücknehmen und als ausgegeben markieren, sobald sie an die Person übergeben wurden. Danach wird der Eintrag entfernt.',
            providedText: 'Wenn ein Gegenstand beansprucht und übergeben wurde, klicke auf „Ausgegeben". Dann verschwindet der Eintrag aus der Liste, zusammen mit seinem Bild.',
            tip: 'Beschreibe den Gegenstand so genau wie möglich und lade ein Foto hoch - so wird er schneller gefunden.',
        },
        themeUser: {
            title: 'Erscheinungsbild',
            subtitle: 'Farbschema und Modus anpassen.',
            sidebarLabel: 'Erscheinungsbild',
            whatIs: 'Was ist das Erscheinungsbild?',
            whatIsText: 'Du kannst das Aussehen der Anwendung anpassen. Es gibt verschiedene Farbschemata, aus denen du wählen kannst.',
            whatIsText2: 'Zusätzlich kannst du zwischen einem hellen, dunklen oder automatischen Modus wechseln.',
            pickTitle: 'Farbschema wählen',
            pickText: 'Klicke auf eines der Farbschemata, um es auszuwählen. Die Farben ändern sich sofort.',
            restrictedTitle: 'Einschränkungen',
            restrictedText: 'Die Verwaltung deiner Wache kann festlegen, ob du ein eigenes Farbschema wählen darfst. Wenn diese Option deaktiviert ist, wird das Standard-Farbschema der Wache verwendet.',
            restrictedControlled: 'Wenn das Farbschema oder der Stil von der Wache kontrolliert wird, siehst du eine entsprechende Hinweismeldung.',
            tip: 'Auch wenn du kein eigenes Farbschema wählen kannst, bleibt der Hell/Dunkel-Modus immer verfügbar.',
        },
        themeManage: {
            title: 'Farbschema verwalten',
            subtitle: 'Standard-Farbschema und Einstellungen für die Wache.',
            sidebarLabel: 'Farbschema',
            whatIs: 'Was sind die Farbschema-Einstellungen?',
            whatIsText: 'Hier legst du das Standard-Farbschema für deine Wache fest. Dieses Farbschema wird für alle Mitglieder verwendet, die kein eigenes gewählt haben - oder wenn die freie Wahl deaktiviert ist.',
            defaultTitle: 'Standard-Farbschema setzen',
            defaultText: 'Wähle aus der Liste das Farbschema, das standardmäßig für alle Mitglieder gelten soll. Es gibt mehrere vordefinierte Farbschemata wie Ember, Midnight, Forest und mehr.',
            allowTitle: 'Eigenes Farbschema erlauben',
            allowText: 'Du kannst steuern, ob Mitglieder ihr eigenes Farbschema wählen dürfen:',
            allowOnText: 'Aktiviert - Mitglieder können in ihren Einstellungen ein eigenes Farbschema wählen.',
            allowOffText: 'Deaktiviert - Alle Mitglieder sehen das Standard-Farbschema der Wache.',
            customTitle: 'Eigene Farben',
            customText: 'Neben den vordefinierten Farbschemata können eigene Farben definiert werden. Diese erscheinen dann als zusätzliche Option im Farbschema-Wähler.',
            customText2: 'Du kannst die Farben für den hellen und dunklen Modus getrennt definieren. Es gibt auch die Möglichkeit, eine Voreinstellung zu laden und darauf aufzubauen.',
            tip: 'Wähle ein Farbschema, das zu eurer Wache passt. Mitglieder können immer noch zwischen Hell und Dunkel wechseln - unabhängig vom gewählten Farbschema.',
        },
        federation: {
            title: 'Föderation',
            subtitle: 'Ressourcen mit anderen Feuerwehren teilen.',
            sidebarLabel: 'Föderation',
            whatIs: 'Was ist die Föderation?',
            whatIsText: 'Mit der Föderation kannst du deine Wache mit anderen Jugendfeuerwehren verbinden. So könnt ihr Inhalte wie Lernmaterial, Quiz-Kataloge oder Prüfungsbögen miteinander teilen.',
            whatIsText2: 'Jede Verbindung wird über einen Einladungscode hergestellt. Beide Wachen müssen der Verbindung zustimmen.',
            partnerListTitle: 'Partnerliste',
            partnerListText: 'Auf der Föderationsseite siehst du alle verbundenen Partnerwachen. Jeder Partner zeigt den Namen der Wache, die Protokollversion und den aktuellen Status an.',
            partnerListText2: 'Die Protokollversion ist die Ember-Version, mit der sich die Föderation zuletzt geändert hat, nicht die beim Partner installierte Version. Zwei aktuelle Instanzen zeigen deshalb oft eine ältere Nummer an. Aufgeklappt zeigt sie für das Grundprotokoll und jede Funktion den Stand des Partners neben dem eigenen, Abweichungen sind rot markiert.',
            statusTitle: 'Partner-Status',
            statusActive: 'Die Verbindung ist aktiv. Inhalte werden gemäß den Berechtigungen geteilt.',
            statusPending: 'Die Verbindung wurde angefragt, aber noch nicht von beiden Seiten bestätigt.',
            statusSuspended: 'Die Verbindung wurde pausiert. Es werden keine Inhalte mehr geteilt, bis sie fortgesetzt wird.',
            addPartnerTitle: 'Partner hinzufügen',
            addPartnerText: 'So verbindest du deine Wache mit einer anderen:',
            step1: 'Klicke auf "Partner hinzufügen".',
            step2: 'Generiere einen Einladungscode und teile ihn mit der anderen Wache.',
            step3: 'Die andere Wache gibt den Code ein und klickt auf "Verbinden".',
            step4: 'Die Verbindung ist hergestellt! Jetzt könnt ihr die Berechtigungen einstellen.',
            acrossInstancesTitle: 'Wachen auf verschiedenen Instanzen',
            acrossInstancesText: 'Der Einladungscode enthält die Adresse der Instanz, auf der er erzeugt wurde. Gibst du einen Code ein, der von woanders stammt, ruft deine Instanz die andere auf, löst den Code dort ein und legt danach beide Seiten die Verbindung an. Der Ablauf ist derselbe wie bei zwei Wachen auf einer Instanz, nur mit einem Anruf dazwischen.',
            acrossInstancesText2: 'Damit das klappt, braucht es eine öffentlich über HTTPS erreichbare andere Instanz und auf beiden Seiten dieselbe Föderations-Version. Ein Einladungscode lässt sich genau einmal einlösen, danach braucht ihr einen neuen. Ein Verzeichnis-Code ohne Einladung schickt der anderen Wache stattdessen eine Anfrage, wie unten beschrieben.',
            requestsTitle: 'Anfragen an Wachen anderer Instanzen',
            requestsText: 'Eine Wache einer anderen Instanz fragst du genauso an wie eine Wache deiner eigenen: über "Verbinden" auf ihrer Kachel im Wachen-Verzeichnis oder mit dem Code, den "Code anfordern" dort zeigt. Deine Instanz schickt die Anfrage an die andere, deren Verwaltung bekommt eine Benachrichtigung und findet die Anfrage auf ihrer Föderations-Seite, mit der Instanz, von der sie kommt.',
            requestsText2: 'Unter "Gesendete Anfragen" siehst du, was noch auf Antwort wartet und was abgelehnt wurde. Nimmt die andere Wache an, steht die Partnerschaft auf beiden Seiten und du wirst benachrichtigt. Lehnt sie ab, kann deine Wache sie erst nach 30 Tagen wieder fragen.',
            requestsText3: 'Anfragen nimmt eine Instanz nur von Instanzen an, die sie aus dem Wachen-Verzeichnis kennt. Läuft die andere Instanz noch mit einer älteren Version von Ember oder kennt sie deine Instanz nicht, steht das in der Meldung. Dann hilft ein Einladungscode, den die andere Wache für dich erzeugt.',
            acrossInstancesText3: 'Geht etwas schief, steht in der Meldung im Dialog, woran es lag: keine Antwort, zu lange gewartet, Code dort schon benutzt, Versionen passen nicht zueinander, Wache dort gelöscht, oder eine Adresse, die von hier aus nicht aufgerufen werden darf.',
            capabilitiesTitle: 'Berechtigungen verwalten',
            capabilitiesText: 'Für jeden Partner kannst du einzeln festlegen, was geteilt wird. Es gibt zwei Richtungen: "Empfangen" bedeutet, dass du Inhalte der anderen Wache sehen kannst. "Senden" bedeutet, dass die andere Wache deine Inhalte sehen kann.',
            capabilitiesText2: 'Du kannst Wiki, Quiz-Kataloge, Prüfungsprotokolle und Inventar-Ausleihe einzeln aktivieren oder deaktivieren.',
            compatibilityTitle: 'Versions-Kompatibilität',
            compatibilityText: 'Jede Funktion wird zwischen den Wachen einzeln auf Kompatibilität geprüft. Nutzen die beiden Wachen unterschiedliche Versionen, wird nur die betroffene Funktion pausiert - alle anderen laufen normal weiter.',
            compatibilityText2: 'Pausierte Funktionen erkennst du am roten Abzeichen in der Partnerverwaltung. Die Schalter kannst du weiterhin ändern - so kannst du eine Freigabe auch dann zurückziehen, wenn die Funktion gerade pausiert ist. Sobald beide Wachen wieder dieselbe Version verwenden, läuft die Funktion automatisch weiter.',
            suspendTitle: 'Pausieren und Beenden',
            suspendText: 'Du kannst eine Partnerschaft jederzeit pausieren oder ganz beenden. Beim Pausieren bleiben die Einstellungen erhalten, aber es werden keine Inhalte mehr geteilt. Beim Beenden wird die Verbindung endgültig gelöscht.',
            publicWaitlistTitle: 'Wartelisten teilen',
            publicWaitlistText: 'Du kannst öffentliche Wartelisten für Partnerwachen sichtbar machen. So können Bewerber bei einer befreundeten Wache auf der Liste landen, wenn bei euch kein Platz mehr frei ist.',
            publicBlogTitle: 'Blog teilen',
            publicBlogText: 'Aktiviere die Blog-Föderation, damit eure Neuigkeiten auf den Wachenseiten der Partner erscheinen.',
            tip: 'Sprich dich vorher mit der anderen Wache ab, welche Inhalte ihr teilen möchtet. So vermeidet ihr Überraschungen.',
        },
        discovery: {
            title: 'Wachen-Verzeichnis',
            subtitle: 'Andere Wachen finden und Föderations-Verbindungen aufbauen.',
            whatIs: 'Was ist das Verzeichnis?',
            whatIsText: 'Im Verzeichnis findest du andere Wachen auf dieser Ember-Instanz, die sich sichtbar gemacht haben. Du kannst direkt eine Föderations-Verbindung anfragen, ohne einen Einladungscode austauschen zu müssen. Dazu kommen die öffentlichen Wachen der anderen Ember-Instanzen, die diese Instanz kennt. Das Verzeichnis steht auch ohne Anmeldung unter /discovery bereit.',
            mapTitle: 'Die Karte',
            mapText: 'Oben auf der Seite steht immer die Karte mit allen Wachen, die einen Standort hinterlegt haben, von dieser und von anderen Instanzen. Jede Markierung trägt den Namen ihrer Wache. Liegen Wachen so dicht beieinander, dass sich die Namen überdecken würden, fasst die Karte sie zu einer Markierung mit ihrer Anzahl zusammen, bis du hineinzoomst. Wachen ohne Standort stehen nur in der Liste.',
            mapChooseText: 'Klickst du auf eine Markierung, öffnet sich die Kachel dieser Wache groß direkt unter der Karte, und die Karte rückt sie in die Mitte. "Auf der Karte" an einer Kachel in der Liste macht dasselbe. Die gewählte Wache steht in der Adresse der Seite, so kannst du einen Link genau zu ihr teilen. Das Suchfeld zwischen Karte und Liste filtert beide zugleich.',
            connectTitle: 'Verbindung anfragen',
            connectText: 'Klicke bei einer Wache auf "Verbinden", um eine Föderations-Partnerschaft anzufragen. Den Button siehst du nur, wenn du angemeldet bist und an deiner Wache Föderationen verwalten darfst. Bei deiner eigenen Wache und bei Wachen, mit denen ihr schon verbunden seid, fehlt er.',
            offersTitle: 'Was eine Kachel zeigt',
            offersText: 'Jede Kachel zeigt Logo, Name, Beschreibung und, falls die Wache sie veröffentlicht, ihre Adresse. Darunter stehen Chips für das, was die Wache öffentlich anbietet: "Warteliste offen" führt direkt zur Anmeldung, "Wiki", "Kalender" und "Blog" zum jeweiligen Teil ihrer öffentlichen Seite. "Zur Wache" erscheint, sobald die Wache irgendetwas öffentlich zeigt.',
            remoteTitle: 'Wachen anderer Instanzen',
            remoteText: 'Eine Wache einer anderen Instanz sieht genauso aus wie eine Wache dieser Instanz. Der einzige Unterschied ist die Zeile unter dem Namen mit der Adresse ihres Servers. Ihre Chips und "Zur Wache" führen auf ihre eigene Instanz. Einen Einladungscode kannst du hier nur bei Wachen dieser Instanz anfordern.',
            remoteListText: 'Gezeigt werden nur Wachen, die ihre Instanz öffentlich anbietet. Die Liste stammt aus einem Zwischenspeicher, den diese Instanz regelmäßig auffrischt: Eine neue oder geänderte Wache erscheint deshalb erst nach einer Weile, und Instanzen, die gesperrt sind oder nicht erreichbar, fehlen.',
            searchTitle: 'Suchen',
            searchText: 'Über das Suchfeld findest du Wachen nach Name, Beschreibung, Ort, Verband oder Instanz. Die Suche reicht über die Wachen dieser und der anderen Instanzen, in der Liste wie auf der Karte.',
            exampleTitle: 'So sieht das Verzeichnis aus',
            exampleText: 'Im Verzeichnis siehst du eine Kachel für jede sichtbare Wache. Deine eigene Wache ist markiert. Bereits verbundene Wachen zeigen ein grünes Badge, die anderen einen Verbinden-Button. Bei Wachen anderer Instanzen steht unter dem Namen die Adresse ihres Servers.',
            sampleHost: 'ember.beispiel.de',
            samplePlace: 'Hauptstraße 1, Altenburg',
            settingsTitle: 'Sichtbarkeits-Einstellungen',
            settingsText: 'Als Manager kannst du unter Föderation → Einstellungen festlegen, ob eure Wache im Verzeichnis sichtbar ist: "Nicht sichtbar", "Nur auf dieser Instanz" oder "Öffentlich". Eine neu gegründete Wache ist zunächst öffentlich gelistet; Wachen, die es schon vorher gab, behalten ihre Einstellung. Du kannst auch eine Beschreibung hinzufügen und euer öffentliches Wiki im Verzeichnis verlinken.',
            tip: 'Die Sichtbarkeit im Verzeichnis und das öffentliche Wiki werden auf derselben Seite konfiguriert - scrolle nach unten zu den Einstellungen.',
        },
        federationSettings: {
            title: 'Einstellungen',
            subtitle: 'Sichtbarkeit im Verzeichnis und öffentliche Inhalte konfigurieren.',
            visibilityTitle: 'Sichtbarkeit',
            visibilityText: 'Lege fest, ob eure Wache im Verzeichnis sichtbar ist: "Nicht sichtbar", "Nur auf dieser Instanz" oder "Öffentlich". Eine neu gegründete Wache ist zunächst öffentlich gelistet; Wachen, die es schon vorher gab, behalten ihre Einstellung. Du kannst auch eine Beschreibung hinzufügen und euer öffentliches Wiki verlinken.',
            publicKbTitle: 'Öffentliches Wiki',
            publicKbText: 'Hier kannst du das öffentliche Wiki aktivieren, das ohne Anmeldung zugänglich ist. Du kannst steuern, ob alle oder nur freigegebene Ordner sichtbar sind.',
            publicCalendarTitle: 'Öffentlicher Kalender',
            publicCalendarText: 'Wenn du den öffentlichen Kalender aktivierst, können Besucher die Termine deiner Wache ohne Anmeldung sehen. Die Kalender-URL kannst du auf eurer Website verlinken.',
            tip: 'Tipp: Die öffentliche URL kannst du direkt auf eurer Website verlinken.',
        },
        federatedKb: {
            title: 'Geteiltes Wiki',
            subtitle: 'Inhalte von Partnerwachen im Wiki.',
            sidebarLabel: 'Geteilte Inhalte',
            whatIs: 'Was sind geteilte Inhalte?',
            whatIsText: 'Wenn deine Wache über die Föderation mit einer anderen Wache verbunden ist, kannst du deren freigegebenes Wiki sehen. So könnt ihr gegenseitig von euren Materialien profitieren.',
            badgeTitle: 'Erkennung geteilter Dateien',
            badgeText: 'Geteilte Dateien erkennst du an einem kleinen Abzeichen mit dem Namen der Partnerwache. Eigene Dateien haben kein solches Abzeichen.',
            filterTitle: 'Geteilte Inhalte ein-/ausblenden',
            filterText: 'Im Wiki gibt es einen Toggle-Button mit dem Label "Geteilt". Wenn du ihn aktivierst, werden die Inhalte der Partnerwachen zusätzlich angezeigt.',
            filterHint: 'Klicke hier, um geteilte Inhalte ein- oder auszublenden.',
            copyTitle: 'Inhalte kopieren',
            copyText: 'Du kannst eine geteilte Datei auf deine eigene Wache kopieren. Klicke dazu auf das Kopieren-Symbol neben der Datei. Die Kopie gehört dann dir und kann frei bearbeitet werden.',
            stationFilterTitle: 'Nach Partnerwache filtern',
            stationFilterText: 'Wenn du geteilte Inhalte aktiviert hast, kannst du zusätzlich nach einer bestimmten Partnerwache filtern. So siehst du nur die Inhalte einer bestimmten Wache.',
            tip: 'Kopierte Dateien sind unabhängig vom Original. Änderungen an der Kopie haben keinen Einfluss auf die Originaldatei der Partnerwache.',
        },
        waitingList: {
            title: 'Wartelisten',
            subtitle: 'Wartelisten für neue Mitglieder verwalten.',
            whatIs: 'Was sind Wartelisten?',
            agesTitle: 'Alter',
            agesText: 'Eine Warteliste kann mit dem Alter arbeiten, sobald sie weiss, wo das Geburtsdatum steht:',
            agesField: 'Ein Datumsfeld wird auf den Typ Geburtsdatum gestellt. Pro Liste gibt es genau eines.',
            agesRegister: 'Mindestalter zur Anmeldung: Wer jünger ist, wird beim öffentlichen Formular abgewiesen.',
            agesJoin: 'Alter für den Beitritt: Wer jünger ist, bleibt auf der Liste, wird aber gekennzeichnet und lässt sich ausblenden.',
            agesConvert: 'Ein bestehendes Datumsfeld lässt sich jederzeit zum Geburtsdatum machen. Die bereits gegebenen Antworten bleiben dabei erhalten.',
            whatIsText: 'Mit Wartelisten) kannst du Anmeldungen von Interessenten sammeln, z.B. von Eltern, die ihr Kind anmelden möchten. Jede Warteliste hat eigene Felder und eine optionale Bewertungsformel.',
            badgeTitle: 'Badge in der Seitenleiste',
            badgeText: 'Die rote Zahl neben „Wartelisten" in der Seitenleiste zeigt, wie viele wartende Einträge du noch nicht gesehen hast. Öffnest du eine Liste, zählen ihre Einträge für dich nicht mehr. Für alle anderen bleibt die Zahl, bis sie die Liste selbst öffnen.',
            howTo: 'So funktioniert es',
            step1: '1. Erstelle eine neue Warteliste mit Name und Beschreibung.',
            step2: '2. Konfiguriere die Felder (z.B. Name, Alter, Geschlecht).',
            step3: '3. Erstelle Einladungslinks, die du an Interessenten schickst.',
            step4: '4. Die Interessenten füllen das Formular aus und werden auf die Warteliste gesetzt.',
            overviewExampleTitle: 'So sieht die Übersicht aus',
            exampleDesc: 'Warteliste für neue Mitglieder',
            entriesTitle: 'Einträge verwalten',
            entriesText: 'Jeder Eintrag zeigt den Namen, die Punktzahl und den Status.',
            statusTitle: 'Status eines Eintrags',
            statusFlowText: 'Ein Eintrag durchläuft die Stufen: Wartend, Eingeladen, Probe, Aufgenommen oder Zurückgezogen.',
            statusAccountText: 'Ein Mitglied entsteht erst mit dem Start der Probezeit, also wenn die Person das erste Mal da ist. Eine Einladung ist bis dahin nur eine Nachricht: Wer absagt oder sich selbst von der Liste nimmt, hinterlässt nichts in der Wache.',
            trialGuardiansText: 'Mit dem Start der Probezeit bekommen auch die Erziehungsberechtigten ein Konto. Sie können sich schon in der Probezeit anmelden, das Kind von Terminen abmelden und sehen auf ihrer Startseite, wie oft es schon da war. Dort können sie die Probezeit auch selbst beenden. Dann wird der Eintrag von der Liste genommen, das Konto des Kindes gelöscht, das eines Erziehungsberechtigten nur, wenn er sonst niemanden betreut und nirgends sonst Mitglied ist, und du wirst benachrichtigt.',
            invitationTitle: 'Einladen und die Antwort',
            invitationText: 'Beim Einladen wählst du einen oder bis zu fünf Termine samt Datum, je Termin optional eine Uhrzeit, zu der die Person da sein soll, und eine persönliche Nachricht. Bei mehreren Terminen sucht sich die Person einen davon aus. Ohne Termin lässt sich nichts senden, und der Dialog zeigt vorher, an welche Adressen die E-Mail geht. Angemeldet wird für die Termine niemand. Über den Link in der E-Mail kann ohne Anmeldung geantwortet werden, jede Antwort optional mit einer Nachricht an euch:',
            invitationComing: 'Ich komme: ihr wisst, dass jemand kommt, und bei mehreren Terminen auch, zu welchem. Der gewählte Termin steht am Eintrag und in der Spalte „Gewählter Termin“ der Liste, nach der sich auch sortieren und filtern lässt. Auf der Seite des Termins steht die Person unter „Kommen zur Probe“, sichtbar für alle, die die Warteliste lesen dürfen.',
            invitationDate: 'Der Termin passt mir nicht, bei mehreren Terminen: Keiner der Termine passt. Interesse besteht weiter, und mit „Andere Termine anbieten" schickst du neue.',
            invitationNo: 'Kein Interesse: die Person möchte nicht mehr gefragt werden.',
            invitationStays: 'Die Antwort steht als Kennzeichen am Eintrag, und der Eintrag bleibt im Abschnitt „Wartend & Eingeladen" stehen. Auch eine Absage verschwindet also nicht aus dem Blick.',
            invitationReminder: 'Bleibt eine Einladung unbeantwortet, erinnert Ember die Familie einmal pro Woche daran, gezählt ab der letzten Mail dazu. Die Erinnerung nennt nur Termine, die noch nicht begonnen haben. Sie endet mit jeder Antwort und sobald kein Termin mehr offen ist; andere Termine starten sie neu. Listen ohne Mailversand erinnern nicht und melden auch nicht, wenn keine Termine mehr offen sind.',
            invitationDatesGone: 'Ein Termin, der schon begonnen hat, wird auf der Antwortseite nicht mehr angeboten und kann nicht mehr zugesagt werden. Sind alle angebotenen Termine vorbei, ohne dass geantwortet wurde, bekommt ihr eine Benachrichtigung, und der Eintrag zeigt „Keine Termine mehr offen“. Dann schickst du andere Termine oder setzt den Eintrag zurück auf die Warteliste.',
            messagesTitle: 'Der Familie schreiben',
            messagesText: 'Auch ihr könnt bei diesen drei Schritten eine Nachricht mitschicken. Der Dialog zeigt vorher, an welche Adressen sie geht:',
            messagesOtherDates: 'Andere Termine anbieten: ersetzt die bisherigen Termine in einem Schritt, der Eintrag bleibt eingeladen. Die Antwort auf die alten Termine verfällt, und die Familie bekommt die neuen per E-Mail und auf der Seite des Eintrags.',
            messagesTrial: 'Probezeit starten: die Familie bekommt eine E-Mail mit eurer Nachricht und dem Termin, den sie gewählt hat. Die Nachricht steht während der Probezeit auch auf der Seite des Eintrags.',
            messagesWithdraw: 'Ausscheiden: geht für eingeladene Einträge und während der Probezeit. Die Familie erfährt per E-Mail, dass sie nicht mehr auf der Warteliste steht. Beendet sie die Probezeit selbst, bekommt sie keine solche E-Mail.',
            messagesNoMail: 'Eine Warteliste, die keine E-Mails verschickt, schreibt niemandem. Neue Termine und die Nachricht zum Start der Probezeit stehen dann nur auf der Seite des Eintrags, und beim Ausscheiden gibt es keine Nachricht, weil der Eintrag mit seiner Seite gelöscht wird.',
            createEntryTitle: 'Neuen Eintrag erstellen',
            createEntryText: 'Trage Vorname, Nachname, Erziehungsberechtigte und Notizen ein.',
            entryDetailTitle: 'Eintrag bearbeiten',
            entryDetailText: 'Auf der Detailseite bearbeitest du die Daten und siehst den Status. Wer die Warteliste bearbeiten darf, kann den Eintrag dort auch löschen, egal in welchem Status er steht.',
            fieldEditorTitle: 'Eigene Felder anlegen',
            fieldEditorText: 'Du kannst eigene Felder mit verschiedenen Typen erstellen. Jedes Feld wird direkt in der '
                + 'Liste bearbeitet, so wie die Felder eines Termins: Name, Typ, Pflichtfeld, die Optionen einer Auswahl '
                + 'und ob das öffentliche Formular es abfragt stehen in seiner Karte. Die Reihenfolge änderst du mit den '
                + 'Pfeilen oder durch Ziehen, und alle Felder werden zusammen mit „Felder speichern“ gespeichert.',
            invites: 'Einladungslinks',
            invitesText: 'Jeder Einladungslink kann einmal (oder mehrfach) benutzt werden. Teile den Link per E-Mail oder Nachricht. Nach der Anmeldung erhält der Nutzer einen persönlichen Link, um seinen Status einzusehen.',
            scoring: 'Bewertungsformel',
            scoringText: 'Du kannst eine Formel definieren, um jeden Eintrag automatisch mit einer Punktzahl zu bewerten. Die Formel verwendet die Feldnamen als Variablen.',
            formulaSyntax: 'Formel-Syntax',
            fieldRef: 'Feld-Referenz',
            fieldRefText: 'Verwende den Feldnamen in eckigen Klammern, um den Wert eines Feldes einzusetzen, z.B. [Alter].',
            examples: 'Beispiele',
            example1: 'Verdoppelt das Alter als Punktzahl.',
            example3: 'Wenn das Alter größer als 8 ist, wird es verdoppelt - sonst bleibt es gleich.',
            generatedFields: 'Automatische Felder',
            generatedFieldsText: 'Diese Felder werden automatisch berechnet und können in der Formel verwendet werden:',
            waitDays: 'Wartezeit in Tagen',
            ageField: 'Berechnetes Alter aus einem Datumsfeld (z.B. alter_Geburtstag)',
            confirmation: 'Bestätigung alle 6 Monate',
            confirmationText: 'Einträge müssen regelmäßig bestätigt werden (Standard: alle 180 Tage). Wenn eine Person nicht bestätigt, wird sie per E-Mail erinnert. Nach 30 weiteren Tagen ohne Bestätigung wird der Eintrag automatisch entfernt.',
            noMailTitle: 'Warteliste ohne E-Mails',
            noMailText: 'In den Einstellungen einer Warteliste kannst du „E-Mails senden" ausschalten. Dann verschickt diese Liste gar nichts mehr:',
            noMailRegistration: 'Eine Anmeldung über das öffentliche Formular muss nicht mehr bestätigt werden und steht sofort bei den ausstehenden Anmeldungen. Eine E-Mail-Adresse ist dort dann keine Pflicht mehr.',
            noMailInvitation: 'Einladungen werden nur noch vermerkt, verschickt werden sie nicht. Du lädst persönlich, telefonisch oder auf einem anderen Weg ein.',
            noMailConfirmation: 'Erinnerungen und Warnungen entfallen, und niemand wird wegen einer fehlenden Bestätigung von der Liste genommen.',
            noMailWhere: 'Gedacht ist das für Wachen, deren Ember-Installation von außen nicht erreichbar ist: Links in einer E-Mail liessen sich dort nicht öffnen. Der Schalter steht beim Anlegen der Liste und danach jederzeit in den Einstellungen zur Verfügung.',
            groupsTitle: 'Gruppen für Probezeit und Beitritt',
            groupsText: 'Die Gruppe für die Probezeit muss Mitglieder auf Probe aufnehmen, die Gruppe für den Beitritt '
                + 'Mitglieder. Passt eine Gruppe nicht, lässt sich die Liste nicht speichern. Beim Beitritt verlässt '
                + 'das Mitglied Gruppen, die nur Mitglieder auf Probe aufnehmen.',
            groupsRuleText: 'Eine Gruppe, die ihre Mitglieder aus einer Regel bekommt, ist in beiden Auswahlen '
                + 'ausgegraut: Wer in ihr ist, bestimmt die Regel, nicht die Warteliste.',
            tip: 'Tipp: Nutze die Bewertungsformel, um die Warteliste automatisch nach Priorität zu sortieren. Die Formel wird bei jeder Ansicht neu berechnet.',
        },
        quiz: {
            overviewTitle: 'Quiz-Modul',
            overviewSubtitle: 'Fragen, Tests und Training',
            overviewTip: 'Das Quiz-Modul ist perfekt, um das Wissen deiner Mitglieder spielerisch zu testen und zu verbessern.',
            whatIs: 'Was ist das Quiz-Modul?',
            whatIsText: 'Mit dem Quiz-Modul kannst du Fragen erstellen, zu Tests zusammenstellen und den Mitgliedern als Online-Test oder zum Üben bereitstellen.',
            pagesTitle: 'Die drei Bereiche',
            pagesText: 'Das Quiz-Modul besteht aus drei Hauptbereichen:',
            pageCatalogs: 'Fragenkataloge',
            pageCatalogsDesc: 'Hier erstellst und verwaltest du Fragen, sortiert in Kategorien.',
            pageTests: 'Tests',
            pageTestsDesc: 'Hier baust du Tests aus Katalog-Fragen und verwaltest Teilnahmen.',
            pageTraining: 'Training',
            pageTrainingDesc: 'Hier können alle Mitglieder Fragen zum Üben beantworten.',
            catalogListTitle: 'Fragenkataloge',
            catalogListSubtitle: 'Fragen verwalten und organisieren',
            whatIsCatalog: 'Was ist ein Katalog?',
            whatIsCatalogText: 'Ein Katalog bündelt die Fragen zu einem Thema. Du kannst beliebig viele Kataloge erstellen und die Fragen in Kategorien einteilen.',
            catalogListHow: 'Wie erstelle ich einen Katalog?',
            catalogListHowText: 'Klicke auf den „Neuer Katalog"-Button und gib einen Namen und eine Beschreibung ein. Danach kannst du Fragen hinzufügen.',
            createCatalogTitle: 'Katalog anlegen',
            createCatalogText: 'So sieht das Formular zum Erstellen aus:',
            createCatalogName: 'Name des Katalogs',
            createCatalogDesc: 'Kurze Beschreibung',
            createCatalogTraining: 'Für Training freigeben - dann können alle Mitglieder die Fragen üben',
            catalogListTip: 'Tipp: Aktiviere „Für Training freigeben", damit Mitglieder die Fragen auch selbst üben können.',
            catalogShareTitle: 'Mit Partnerwachen teilen',
            catalogShareText: 'An jedem eigenen Katalog steht ein Teilen-Symbol. Damit gibst du den Katalog für alle Partnerwachen frei, ein zweiter Klick nimmt die Freigabe wieder zurück. Geteilte Kataloge tragen in der Liste die Markierung „Mit Partnerwachen geteilt“.',
            catalogCopyTitle: 'Kataloge von Partnern übernehmen',
            catalogCopyText: 'Kataloge, die eine Partnerwache teilt, stehen mit ihrem Wachennamen in der Liste. Mit dem Kopieren-Symbol legst du eine eigene Kopie mit allen Fragen an.',
            catalogDetailTitle: 'Katalog bearbeiten',
            catalogDetailSubtitle: 'Fragen und Kategorien verwalten',
            addQuestionsTitle: 'Fragen hinzufügen',
            addQuestionsText: 'Klicke auf „Neue Frage", wähle den Fragetyp und fülle die Details aus. Jede Frage hat einen Fragetext und je nach Typ unterschiedliche Einstellungen.',
            categoriesTitle: 'Kategorien',
            categoriesText: 'Du kannst Kategorien erstellen, um deine Fragen zu sortieren (z.B. „Grundlagen", „Ausrüstung"). Jede Frage kann einer Kategorie zugeordnet werden.',
            questionTypesTitle: 'Fragetypen',
            questionTypesIntro: 'Es gibt verschiedene Fragetypen:',
            typeMultipleChoiceText: 'Multiple Choice - eine oder mehrere richtige Antworten aus einer Liste. Die Antwortmöglichkeiten trägst du einzeln ein, eine pro Zeile; das Kästchen daneben markiert die richtige, und mit den Pfeilen änderst du die Reihenfolge.',
            typeFillBlankText: 'Lückentext - Du schreibst den ganzen Satz und setzt jedes Lückenwort in eckige Klammern, z. B. Ein C-Schlauch ist [15 Meter] lang.',
            typeFreeAnswerText: 'Freitext - eigene Antwort in einem Textfeld',
            typeConnectText: 'Zuordnung - Paare aus linker und rechter Seite verbinden',
            typeImageTextText: 'Bild & Text - ein Bild wird gezeigt, dazu eine Textantwort',
            typeTrueFalseText: 'Wahr/Falsch - eine Aussage bewerten',
            typeOrderingText: 'Reihenfolge - Elemente in die richtige Reihenfolge bringen',
            typeImageLabelText: 'Bild beschriften - Begriffe werden auf das Bild der Frage gesetzt. Mit nummerierten Markern sind die Stellen im Bild sichtbar. Mit Zonen ist im Bild nichts markiert, und ein Begriff zählt, wenn er innerhalb seiner Zone liegt. Falsche Begriffe kannst du zusätzlich zur Auswahl anbieten.',
            typeImageLabelPaperText: 'Auf dem Papierbogen wird neben jeden Begriff die Nummer seines Markers geschrieben. Bei Zonen wird die Stelle im Bild eingekreist und mit der Nummer des Begriffs beschriftet.',
            typeImageMatchText: 'Bilder zuordnen - zu jedem Bild gehört genau ein Begriff. Die Bilder fügst du einzeln hinzu, gespeichert werden sie zusammen mit der Frage. Falsche Begriffe kannst du zusätzlich zur Auswahl anbieten.',
            typeImageMatchPaperText: 'Auf dem Papierbogen trägt jedes Bild einen Buchstaben, und dazu wird die Nummer des passenden Begriffs geschrieben.',
            reportsTitle: 'Anmerkungen zu Fragen',
            reportsText: 'Wer mit dem Katalog übt, kann eine Frage melden, wenn eine Antwort falsch oder veraltet ist oder die Frage sich doppeldeutig liest. Solche Anmerkungen stehen hier direkt an der betroffenen Frage, mit Namen und Datum.',
            reportsAcknowledge: 'Arbeite die Anmerkung in die Frage ein und klicke dann auf Erledigt. Damit verschwindet sie, und was hier stehen bleibt, ist nur das, was noch offen ist.',
            catalogDetailTip: 'Tipp: Punkte werden automatisch berechnet, du kannst sie aber auch manuell überschreiben.',
            testListTitle: 'Tests',
            testListSubtitle: 'Tests erstellen und verwalten',
            whatIsTest: 'Was ist ein Test?',
            whatIsTestText: 'Ein Test besteht aus Abschnitten. Jeder Abschnitt zieht eine bestimmte Anzahl Fragen aus einem oder mehreren Katalogen. So kannst du gemischte Prüfungen erstellen.',
            testListHow: 'Wie erstelle ich einen Test?',
            testListHowText: 'Klicke auf „Neuer Test", gib einen Titel ein und füge Abschnitte hinzu. Jeder Abschnitt wählt Fragen aus Katalogen.',
            testListPaperText: 'Hast du einen Test auf Papier geschrieben und die Antworten wurden danach eingetragen, trägt dein Versuch das Zeichen „Papier".',
            testListExampleTitle: 'So sieht die Testliste aus',
            createTestTitle: 'Test anlegen',
            createTestText: 'So sieht das Formular aus:',
            createTestName: 'Testname',
            createTestDesc: 'Beschreibung',
            createTestTime: 'Zeitlimit (optional)',
            createTestShuffle: 'Fragen mischen',
            testListTip: 'Tipp: Setze ein Zeitlimit, um echte Prüfungsbedingungen zu simulieren.',
            testDetailTitle: 'Test-Details',
            testDetailSubtitle: 'Test verwalten und Ergebnisse ansehen',
            lifecycleTitle: 'Test-Ablauf',
            lifecycleText: 'Ein Test durchläuft drei Phasen:',
            statusDraftDesc: 'Entwurf - der Test wird noch bearbeitet',
            statusActiveDesc: 'Aktiv - Mitglieder können den Test schreiben',
            statusClosedDesc: 'Geschlossen - keine neuen Teilnahmen mehr möglich',
            sectionsTitle: 'Abschnitte & Quellen',
            sectionsText: 'Jeder Abschnitt zeigt an, aus welchem Katalog wie viele Fragen gezogen werden.',
            frozenQuestionsTitle: 'Testfragen generieren & prüfen',
            frozenQuestionsText: 'Bevor du einen Test aktivierst, kannst du die Fragen generieren und überprüfen. Klicke auf „Fragen generieren", um die Auswahl zu sehen. Alle Teilnehmer bekommen dann genau diese Fragen.',
            frozenQuestionsSwapText: 'Einzelne Fragen kannst du austauschen - entweder per Zufall oder indem du eine bestimmte Frage aus dem Katalog auswählst.',
            frozenQuestionsActivateText: 'Wenn du mit der Auswahl zufrieden bist, aktiviere den Test. Danach können die Fragen nicht mehr geändert werden.',
            gradingTitle: 'Bewertung',
            gradingText: 'Multiple Choice und Wahr/Falsch werden automatisch bewertet. Freitext-Antworten musst du selbst bewerten, indem du auf eine Teilnahme klickst.',
            paperCodeText: 'Unter „Ergebnisse" kannst du den Code eines ausgefüllten Papierbogens eintippen. So öffnest du die Seite, auf der du die Antworten des Bogens einträgst.',
            paperSheetsText: 'Darunter steht die Liste aller gedruckten Papierbögen mit ihrem Status.',
            practicalResultsText: 'Hat der Test einen praktischen Teil, steht bei jedem Versuch die Gesamtpunktzahl aus Theorie und Praxis. Fehlt das Ergebnis aus dem Durchlauf noch, steht dort „Praxis offen". Sobald es feststeht, zeigt ein Zeichen, ob der Test bestanden ist.',
            practicalTitle: 'Praktischer Teil',
            practicalText: 'Im Reiter „Test" kannst du einen offenen Prüfungsdurchlauf als praktischen Teil wählen. Wer den Test abgibt, kommt automatisch auf diesen Durchlauf. Das gilt auch, wenn die Antworten von einem Papierbogen eingetragen werden.',
            practicalThresholdText: 'Optional legst du eine Bestehensgrenze in Prozent fest. Sie gilt für die Punkte aus Theorie und Praxis zusammen. Bleibt das Feld leer, gibt es keine Grenze.',
            practicalChangeText: 'Wechselst du den Durchlauf, zählen schon übernommene Ergebnisse aus dem alten Durchlauf nicht mehr. Vor dem Speichern erscheint dann eine Rückfrage mit der Zahl der betroffenen Versuche.',
            accessTitle: 'Zugang',
            accessText: 'Du kannst einzelnen Mitgliedern einen Sonderzugang gewähren, z.B. wenn jemand den Test nachholen muss.',
            testDetailTip: 'Tipp: Schließe den Test erst, wenn alle Teilnahmen bewertet sind.',
            trainingTitle: 'Training',
            trainingSubtitle: 'Fragen üben und Wissen testen',
            trainingWhatIs: 'Was ist das Training?',
            trainingWhatIsText: 'Im Training kannst du Fragen aus freigegebenen Katalogen üben. Du beantwortest eine Frage nach der anderen und siehst danach die richtige Antwort.',
            trainingStep1: '1. Kataloge wählen',
            trainingStep1Text: 'Wähle einen oder mehrere Kataloge aus, die du üben möchtest.',
            trainingStep2: '2. Fragen beantworten',
            trainingStep2Text: 'Du bekommst eine Frage nach der anderen. Gib deine Antwort ein und klicke auf „Antwort zeigen".',
            trainingStep3: '3. Richtige Antwort sehen',
            trainingStep3Text: 'Die richtige Antwort wird angezeigt. Klicke auf „Nächste Frage", um weiterzumachen.',
            trainingPicturesText: 'Bei Bildfragen erscheint das Bild mit deinen gesetzten Begriffen: grün, was stimmt, rot, was nicht stimmt. Darunter steht zu jedem Begriff, wo er hingehört.',
            trainingReport: 'Eine Frage melden',
            trainingReportText: 'Wenn eine Antwort falsch oder veraltet ist, die Frage sich doppeldeutig liest oder zwei Antworten gleich gut passen, kannst du das unter jeder Frage melden. Schreib in einem Satz, was nicht stimmt.',
            trainingReportWhere: 'Deine Anmerkung steht danach im Katalog direkt an der Frage. Wer den Katalog pflegt, arbeitet sie ein und hakt sie ab, womit sie wieder verschwindet.',
            trainingFinish: 'Fertig!',
            trainingFinishText: 'Wenn du alle Fragen durchgearbeitet hast, kannst du die Runde neu starten.',
            trainingTip: 'Tipp: Übe regelmäßig - so bleibst du fit für den nächsten Test!',
            ai: {
                title: 'KI-Generierung',
                subtitle: 'Fragen automatisch erstellen lassen',
                whatIs: 'Was ist die KI-Generierung?',
                whatIsText: 'Die KI-Generierung erstellt automatisch Fragen für deine Kataloge. Du wählst den Fragetyp, die Kategorie und die Anzahl - die KI formuliert passende Fragen.',
                howTo: 'Wie funktioniert es?',
                step1: '1. Öffne einen Fragenkatalog und klicke auf "Fragen generieren".',
                step2: '2. Wähle für jede Zeile einen Fragetyp, die Anzahl und optional eine Kategorie.',
                step3: '3. Klicke auf "Generieren" - du siehst eine Vorschau der Fragen.',
                step4: '4. Prüfe die Fragen, lehne einzelne ab oder lass sie neu generieren.',
                step5: '5. Klicke auf "Ausgewählte übernehmen" um die guten Fragen zum Katalog hinzuzufügen.',
                providers: 'Unterstützte Anbieter',
                providersText: 'Aktuell werden OpenAI, Google Gemini, Anthropic Claude, DeepSeek und Mistral unterstützt. Den API-Schlüssel legst du im Entwicklerbereich des jeweiligen Anbieters an, bei DeepSeek unter platform.deepseek.com und bei Mistral unter console.mistral.ai.',
                apiKey: 'API-Schlüssel',
                apiKeyText: 'Deinen API-Schlüssel speicherst du in deinem Konto. Er wird verschlüsselt abgelegt und nie wieder an den Browser geschickt, du siehst nur seine letzten vier Zeichen. Er gilt in jedem Browser, in dem du angemeldet bist. Hast du keinen eigenen, nutzt die KI den Schlüssel, den deine Wache hinterlegt hat.',
                tip: 'Tipp: Die KI liefert bessere Ergebnisse, wenn du einen guten Prompt mit Thema und Kontext angibst.',
            },
        },
        typePermissions: {
            title: 'Typberechtigungen',
            subtitle: 'Zusätzliche Berechtigungen pro Mitgliedstyp festlegen.',
            whatIs: 'Was sind Typberechtigungen?',
            whatIsText: 'Lege für deine Station fest, welche zusätzlichen Berechtigungen alle Mitglieder eines bestimmten Typs automatisch erhalten. Berechtigungen eines ausgeschalteten Moduls stehen nicht zur Auswahl; bereits vergebene bleiben gespeichert und gelten wieder, sobald das Modul eingeschaltet ist.',
            howTo: 'Wie funktioniert es?',
            howToText: 'Wähle links einen Mitgliedstyp aus. Rechts siehst du die Berechtigungen für diesen Typ.',
            exampleTitle: 'So sieht die Seite aus',
            typeTrial: 'Probe',
            typeTrialDesc: 'Probemitglieder ohne Standardberechtigungen.',
            typeMember: 'Mitglied',
            typeMemberDesc: 'Standardmitglieder der Station.',
            typeGuardian: 'Erziehungsberechtigter',
            typeGuardianDesc: 'Verwalten zugeordnete Mitglieder.',
            typeTeam: 'Team',
            typeTeamDesc: 'Betreuer und Teamer der Station.',
            typeManager: 'Leitung',
            typeManagerDesc: 'Leitungsmitglieder mit Verwaltungsrechten.',
            stackingTitle: 'Zusammenspiel mit anderen Berechtigungen',
            stackingText: 'Typberechtigungen wirken zusätzlich zu Gruppenberechtigungen und individuellen Berechtigungen.',
            tip: 'Typberechtigungen sind praktisch, um allen Mitgliedern eines Typs dieselbe Berechtigung zu geben.',
        },
        boardOverview: {
            title: 'Boards',
            subtitle: 'Aufgaben mit Kanban-Boards organisieren.',
            whatIs: 'Was sind Boards?',
            whatIsText: 'Boards sind Aufgaben-Tafeln. Du erstellst Aufgaben als Tickets und schiebst sie durch Spalten wie „Offen", „In Arbeit" und „Erledigt".',
            whatIsText2: 'Jedes Board hat ein Kürzel. Das Kürzel erscheint vor jeder Ticket-Nummer, zum Beispiel PLAN-1 oder DEV-42.',
            howTo: 'Wie benutze ich die Übersicht?',
            howToText: 'Auf der Übersichtsseite siehst du alle Boards als Karten. Jede Karte zeigt den Namen, das Kürzel und wie viele Tickets das Board hat.',
            howToText2: 'Klicke auf eine Karte, um das Board zu öffnen und die Tickets zu sehen.',
            managerTitle: 'Was kann ich als Verwalter tun?',
            managerText: 'Du kannst neue Boards erstellen, bestehende Boards löschen und die Einstellungen eines Boards öffnen.',
            managerCreate: 'Klicke oben rechts auf den Button „Board erstellen", um ein neues Board anzulegen.',
            managerSettings: 'Das Zahnrad-Symbol auf jeder Board-Karte öffnet die Einstellungen des Boards.',
            managerDelete: 'Der rote Papierkorb auf jeder Karte löscht das Board. Du wirst vorher gefragt, ob du sicher bist.',
            memberTitle: 'Was sehe ich als Mitglied?',
            memberText: 'Du siehst alle Boards, auf die du Zugriff hast. Klicke auf ein Board, um die Tickets zu sehen.',
            memberNoActions: 'Als Mitglied kannst du keine Boards erstellen oder löschen. Das können nur Verwalter.',
            exampleTitle: 'So sieht die Übersicht aus',
            tip: 'Boards müssen als Modul in den Stationseinstellungen aktiviert sein. Nur Verwalter mit der Berechtigung „Boards" können neue Boards erstellen.',
        },
        boardManage: {
            title: 'Boards verwalten',
            sidebarLabel: 'Verwalten',
            subtitle: 'Boards erstellen, bearbeiten und löschen.',
            whatIs: 'Was ist diese Seite?',
            whatIsText: 'Hier verwaltest du alle Boards deiner Wache. Du kannst neue Boards erstellen, bestehende löschen und zu den Einstellungen navigieren.',
            createTitle: 'Board erstellen',
            createText: 'Klicke oben rechts auf „Board erstellen". Es öffnet sich ein Fenster mit diesen Feldern:',
            createName: 'Name - Der Anzeigename des Boards.',
            createShortKey: 'Kürzel - Ein kurzes Wort in Großbuchstaben (z.B. DEV oder PLAN). Es wird vor jede Ticket-Nummer gesetzt.',
            createDesc: 'Beschreibung - Eine kurze Erklärung, wofür das Board gedacht ist. Optional.',
            createPreset: 'Vorlage - Wähle eine Spalten-Vorlage für den Start. Du kannst die Spalten später in den Einstellungen ändern.',
            createModalTitle: 'So sieht das Erstellen-Fenster aus',
            deleteTitle: 'Board löschen',
            deleteText: 'Klicke auf das rote Papierkorb-Symbol auf der Karte des Boards. Es erscheint eine Sicherheitsabfrage.',
            deleteWarning: 'Wenn du ein Board löschst, gehen alle Tickets und Daten darin verloren. Das kann nicht rückgängig gemacht werden.',
            settingsTitle: 'Einstellungen öffnen',
            settingsText: 'Klicke auf das Zahnrad-Symbol auf der Board-Karte. Dort kannst du Spalten, Labels, Felder und Zugriffsrechte anpassen.',
            tip: 'Das Kürzel eines Boards kann nach dem Erstellen nicht mehr geändert werden. Wähle es sorgfältig!',
        },
        boardView: {
            title: 'Board-Ansicht',
            sidebarLabel: 'Board-Ansicht',
            subtitle: 'Tickets auf dem Kanban-Board verwalten.',
            whatIs: 'Was ist die Board-Ansicht?',
            whatIsText: 'Hier siehst du alle Tickets eines Boards in Spalten sortiert. Jede Spalte steht für einen Status, zum Beispiel „Offen" oder „Erledigt".',
            whatIsText2: 'Tickets wandern von links nach rechts durch die Spalten, bis sie fertig sind.',
            lanesTitle: 'Spalten verstehen',
            lanesText: 'Jede Spalte hat einen farbigen Streifen oben und zeigt die Anzahl der Tickets. Die Spalten werden vom Verwalter in den Board-Einstellungen festgelegt.',
            dragTitle: 'Tickets verschieben',
            dragText: 'Ziehe eine Ticket-Karte mit der Maus in eine andere Spalte. Auf dem Handy oder Tablet hältst du die Karte kurz gedrückt und ziehst sie dann mit dem Finger. Das ändert den Status des Tickets.',
            dragText2: 'Du kannst Tickets auch innerhalb einer Spalte nach oben oder unten ziehen, um die Reihenfolge zu ändern.',
            dragText3: 'Ohne Ziehen geht es über das Menü mit den drei Punkten oben rechts auf jeder Karte: „Nach oben" und „Nach unten" ändern die Reihenfolge, „Nach" mit dem Namen einer Spalte setzt das Ticket ans Ende dieser Spalte. Das Menü erreichst du auch mit der Tastatur.',
            ticketTitle: 'Was steht auf einer Ticket-Karte?',
            ticketText: 'Jede Karte zeigt die wichtigsten Infos auf einen Blick:',
            ticketItem1: 'Titel des Tickets',
            ticketItem2: 'Labels als farbige Badges',
            ticketItem3: 'Priorität als Symbol (Pfeile hoch oder runter)',
            ticketItem4: 'Fälligkeitsdatum mit Kalender-Symbol',
            ticketItem5: 'Zugewiesene Person als Avatar rechts unten',
            ticketItem6: 'Ticket-Nummer (z.B. DEV-42) rechts unten',
            ticketItem7: 'Checklisten-Fortschritt als Balken',
            ticketItem8: 'Anhänge-Anzahl mit Büroklammer-Symbol',
            timeDotsTitle: 'Was bedeuten die farbigen Punkte?',
            timeDotsText: 'Die Punkte zeigen, wie lange ein Ticket schon in der aktuellen Spalte liegt.',
            timeDots1: 'Grüne Punkte: Weniger als 8 Tage - alles normal.',
            timeDots2: 'Orange Punkte: 8 bis 14 Tage - das Ticket liegt schon eine Weile.',
            timeDots3: 'Rote Punkte: Mehr als 14 Tage - hier sollte sich jemand darum kümmern.',
            prioritiesTitle: 'Prioritäten',
            prioritiesText: 'Die Priorität wird als Pfeil-Symbol auf der Karte angezeigt. Je höher die Priorität, desto mehr sollte sich jemand darum kümmern.',
            labelsTitle: 'Labels',
            labelsText: 'Labels sind farbige Schilder, mit denen du Tickets nach Thema sortieren kannst. Jedes Board hat seine eigenen Labels.',
            checklistProgressTitle: 'Checklisten-Fortschritt',
            checklistProgressText: 'Hat das Ticket eine Checkliste, zeigt ein Balken auf der Karte, wie viele Punkte schon erledigt sind. Wenn alle Punkte erledigt sind, wird der Balken grün.',
            checklistProgressPartial: 'Teilweise erledigt (2 von 3)',
            checklistProgressDone: 'Alles erledigt (4 von 4)',
            filterTitle: 'Filtern und Suchen',
            filterText: 'Über dem Board findest du verschiedene Filter:',
            filterSearch: 'Suchfeld - Suche nach Ticket-Titel oder Nummer. Ergebnisse erscheinen als Dropdown.',
            filterAssignee: 'Personen-Avatare - Klicke auf ein Bild, um nur Tickets dieser Person zu sehen. Klicke auf das Gruppen-Symbol, um alle zu sehen.',
            filterLabel: 'Label-Filter - Wähle ein oder mehrere Labels, um nur passende Tickets anzuzeigen.',
            createTicketTitle: 'Neues Ticket erstellen',
            createTicketText: 'Klicke oben rechts auf „Ticket erstellen". Im Schnell-Dialog kannst du Titel, Spalte, Priorität, Person und Fälligkeitsdatum angeben.',
            createTicketMore: 'Über „Mehr Optionen" kommst du zur erweiterten Ansicht mit Beschreibung, Checkliste und weiteren Feldern.',
            backlogTitle: 'Backlog und Archiv',
            backlogText: 'Links über dem Board findest du den Backlog-Button. Der Backlog sammelt Tickets, die noch nicht eingeplant sind.',
            archiveText: 'In der letzten Spalte erscheint ein Archiv-Button, wenn ältere erledigte Tickets automatisch ausgeblendet wurden.',
            exampleTitle: 'So sieht das Board aus',
            tip: 'Klicke auf eine Ticket-Karte, um die Details zu öffnen. Dort kannst du Beschreibung, Kommentare, Checkliste und mehr bearbeiten.',
        },
        ticketCreate: {
            title: 'Ticket erstellen',
            sidebarLabel: 'Ticket erstellen',
            subtitle: 'Ein neues Ticket mit allen Details anlegen.',
            whatIs: 'Was ist diese Seite?',
            whatIsText: 'Hier erstellst du ein neues Ticket mit allen Details. Das Formular hat zwei Spalten: links gibst du den Inhalt ein, rechts legst du die Einstellungen fest.',
            whatIsText2: 'Wenn du aus dem Schnelldialog auf dem Board kommst, sind die dort eingegebenen Daten schon vorausgefüllt.',
            formTitle: 'So ist das Formular aufgebaut',
            formText: 'Auf der linken Seite steht der Titel, die Beschreibung, die Checkliste, Weblinks und Ticket-Verknüpfungen. Rechts wählst du die Spalte, Priorität, die zugewiesene Person, das Fälligkeitsdatum und Labels.',
            exampleTitle: 'So sieht das Formular aus',
            checkItem1: 'Helme prüfen',
            checkItem2: 'Jacken kontrollieren',
            weblinkExample: 'Bestellliste Feuerwehr-Shop',
            linkedTicketExample: 'Material bestellen',
            exampleTicketTitle: 'Ausrüstung für Wettkampf prüfen',
            exampleDescription: "Alle Helme und Jacken auf Vollständigkeit prüfen. {'@'}Lisa bitte die Schläuche kontrollieren.",
            laneToDo: 'Zu erledigen',
            startLaneTitle: 'In welcher Spalte startet ein Ticket?',
            startLaneText: 'Neue Tickets können nur im Backlog oder in der ersten Spalte des Boards erstellt werden. So wandern Tickets immer den vorgesehenen Weg durch das Board.',
            linkTypesTitle: 'Was bedeuten die Verknüpfungs-Typen?',
            linkTypesText: 'Du kannst ein neues Ticket direkt mit bestehenden Tickets verknüpfen. Jede Verknüpfung hat einen Typ:',
            linkRelatesDesc: 'Die Tickets haben miteinander zu tun, aber keines hält das andere auf.',
            linkBlocksDesc: 'Ein Ticket kann erst bearbeitet werden, wenn das andere fertig ist.',
            linkCausesDesc: 'Ein Ticket ist der Grund, warum das andere entstanden ist.',
            mentionsTitle: 'Personen erwähnen',
            mentionsText: "In der Beschreibung kannst du mit {'@'} andere Mitglieder erwähnen. Tippe {'@'} und dann den Namen. Die Person wird benachrichtigt.",
            tip: 'Wenn du im Schnelldialog auf dem Board schon Daten eingegeben hast, werden diese automatisch in dieses Formular übernommen.',
        },
        ticketDetail: {
            title: 'Ticket-Details',
            sidebarLabel: 'Ticket-Details',
            subtitle: 'Alle Informationen zu einem Ticket einsehen und bearbeiten.',
            whatIs: 'Was ist diese Seite?',
            whatIsText: 'Hier siehst du alle Informationen zu einem Ticket. Du kannst die Beschreibung lesen, Kommentare schreiben, die Checkliste bearbeiten und den Verlauf verfolgen.',
            whatIsText2: 'Die Seite hat zwei Bereiche: links der Hauptinhalt und rechts eine Seitenleiste mit den wichtigsten Einstellungen.',
            headerTitle: 'Kopfbereich',
            headerText: 'Oben siehst du die Ticket-Nummer (z.B. JF-42) und den Titel. Rechts findest du das Auge zum Beobachten und das Drei-Punkte-Menü.',
            clickToEditTitle: 'Klicken zum Bearbeiten',
            clickToEditText: 'Viele Felder auf dieser Seite kannst du direkt bearbeiten, indem du drauf klickst. Der Titel, die Beschreibung und die Felder in der Seitenleiste funktionieren so.',
            clickToEditText2: 'Wenn du auf den Titel klickst, wird er zu einem Textfeld. Drücke Enter oder klicke woanders, um zu speichern.',
            layoutTitle: 'So sieht die Ticket-Ansicht aus',
            layoutText: 'Links steht der Hauptinhalt mit Beschreibung, Checkliste, Verknüpfungen und Aktivität. Rechts die Seitenleiste mit Spalte, Priorität, Person und Datum.',
            dummyTitle: 'Ausrüstung für Wettkampf prüfen',
            dummyDescription: 'Alle Helme und Jacken auf Vollständigkeit prüfen. Defekte Teile sofort melden.',
            checkItem1: 'Helme zählen',
            checkItem2: 'Jacken prüfen',
            checkItem3: 'Schläuche kontrollieren',
            linkedTicket1: 'Material bestellen',
            linkedTicket2: 'Wettkampf-Termine festlegen',
            weblinkExample: 'Bestellliste Feuerwehr-Shop',
            attachmentExample: 'teilnehmerliste.csv',
            attachmentPdf: 'anleitung.pdf',
            kbLinkExample: 'Ausbildung / Wettkampf-Vorbereitung',
            commentExample1: 'Ich habe die Helme gezählt. Es fehlen zwei.',
            commentReply1: 'Danke! Ich bestelle die fehlenden nach.',
            laneInProgress: 'In Arbeit',
            customFieldExample: 'Zeitaufwand (Stunden)',
            addMenuTitle: 'Das Plus-Menü',
            addMenuText: 'Über den Plus-Button unter dem Titel kannst du dem Ticket neue Inhalte hinzufügen. Es öffnet sich ein Menü mit diesen Optionen:',
            sidebarTitle: 'Die Seitenleiste',
            sidebarText: 'Rechts siehst du die wichtigsten Einstellungen des Tickets. Klicke auf ein Feld, um es zu ändern. Ganz unten stehen das Erstellungs- und Änderungsdatum.',
            sidebarLaneText: 'Die Spalte wird als farbiger Button oben in der Seitenleiste angezeigt. Klicke darauf, um die Spalte zu wechseln. Das Dropdown zeigt nur die benachbarten Spalten.',
            linkTypesTitle: 'Verknüpfungs-Typen',
            linkTypesText: 'Verknüpfungen zeigen, wie Tickets zusammenhängen:',
            linkRelatesDesc: 'Die Tickets haben miteinander zu tun.',
            linkBlocksDesc: 'Ein Ticket wartet darauf, dass das andere fertig wird.',
            linkCausesDesc: 'Ein Ticket ist der Auslöser für das andere.',
            activityTitle: 'Aktivität und Verlauf',
            activityText: 'Unter dem Hauptinhalt findest du drei Tabs:',
            tabComments: 'Kommentare',
            tabCommentsDesc: 'Hier schreibst du Nachrichten und Antworten. Kommentare können verschachtelt sein. Deine eigenen Kommentare kannst du ändern und löschen, und wer Boards verwaltet, kann auch die Kommentare anderer löschen.',
            tabChanges: 'Änderungen',
            tabChangesDesc: 'Zeigt alle Spalten-Wechsel, Prioritätsänderungen, Label-Änderungen und andere Bearbeitungen.',
            tabAll: 'Alle',
            tabAllDesc: 'Zeigt Kommentare und Änderungen zusammen in zeitlicher Reihenfolge.',
            watchTitle: 'Ticket beobachten',
            watchText: 'Klicke auf das Auge oben rechts, um das Ticket zu beobachten. Du bekommst dann Benachrichtigungen bei neuen Kommentaren und Änderungen.',
            deleteTitle: 'Ticket löschen',
            deleteText: 'Über das Drei-Punkte-Menü oben rechts kannst du das Ticket löschen. Diese Option sehen nur Personen mit Bearbeitungsrechten.',
            deleteModalTitle: 'So sieht die Sicherheitsabfrage aus',
            deleteConfirm: 'Soll dieses Ticket wirklich gelöscht werden?',
            tip: 'Klicke einfach auf ein Feld, um es zu bearbeiten. Du brauchst keinen extra Bearbeiten-Button.',
            tip2: 'Du kannst ein Ticket archivieren, indem du es in die letzte Spalte verschiebst. Nach der eingestellten Anzahl Tage wird es automatisch ins Archiv verschoben.',
        },
        backlog: {
            title: 'Backlog',
            sidebarLabel: 'Backlog',
            subtitle: 'Ungeplante Tickets auf einen Blick.',
            whatIs: 'Was ist der Backlog?',
            whatIsText: 'Der Backlog ist eine Liste mit Tickets, die noch keiner Spalte auf dem Board zugeordnet sind. Hier sammelst du Aufgaben, bevor sie eingeplant werden.',
            howTo: 'Wie benutze ich den Backlog?',
            howToText: 'Der Backlog zeigt dir eine Tabelle mit allen ungeplanten Tickets. Du siehst die Ticket-Nummer, den Titel, die Priorität, die zugewiesene Person und das Fälligkeitsdatum.',
            howToClick: 'Klicke auf ein Ticket, um seine Detailseite zu öffnen. Dort kannst du das Ticket bearbeiten und in eine Spalte auf dem Board verschieben.',
            howToBack: 'Mit dem Zurück-Pfeil oben links kommst du zurück zum Board.',
            exampleTitle: 'So sieht der Backlog aus',
            emptyTitle: 'Wenn der Backlog leer ist',
            emptyText: 'Wenn keine Tickets im Backlog sind, siehst du einen Hinweis. Neue Tickets kannst du auf dem Board oder in der Ticket-Erstellung anlegen.',
            tip: 'Der Backlog muss in den Board-Einstellungen aktiviert werden. Wenn er deaktiviert ist, werden Tickets direkt in einer Spalte erstellt.',
            dummyTitle1: 'Einladungen vorbereiten',
            dummyTitle2: 'Logo-Entwurf prüfen',
            dummyTitle3: 'Ausrüstung bestellen',
            dummyName1: 'Max Müller',
            dummyName2: 'Lena Schmidt',
        },
        archived: {
            title: 'Archiv',
            sidebarLabel: 'Archiv',
            subtitle: 'Abgeschlossene Tickets nachschlagen.',
            whatIs: 'Was sind archivierte Tickets?',
            whatIsText: 'Tickets in der letzten Spalte werden nach einer bestimmten Anzahl Tage automatisch archiviert. Sie verschwinden dann vom Board, bleiben aber im Archiv erhalten.',
            whatIsText2: 'Das Archiv ist eine reine Leseansicht. Du kannst dir die Tickets anschauen, aber sie nicht direkt bearbeiten oder zurück auf das Board verschieben.',
            howTo: 'Wie benutze ich das Archiv?',
            howToText: 'Das Archiv zeigt dir eine Tabelle mit allen archivierten Tickets. Du siehst die Ticket-Nummer, den Titel, Labels, die Priorität, die zugewiesene Person und das Fälligkeitsdatum.',
            howToClick: 'Klicke auf ein Ticket, um seine Detailseite zu öffnen.',
            howToBack: 'Mit dem Zurück-Pfeil oben links kommst du zurück zum Board.',
            filterTitle: 'Nach Labels filtern',
            filterText: 'Wenn das Board Labels hat, siehst du oben eine Leiste mit farbigen Badges. Klicke auf ein Label, um nur Tickets mit diesem Label anzuzeigen. Du kannst mehrere Labels gleichzeitig auswählen.',
            filterClear: 'Klicke auf das X neben den Labels, um den Filter zurückzusetzen.',
            exampleTitle: 'So sieht das Archiv aus',
            emptyTitle: 'Wenn das Archiv leer ist',
            emptyText: 'Wenn noch keine Tickets archiviert wurden, siehst du einen Hinweis. Tickets werden erst nach der eingestellten Anzahl Tage archiviert.',
            tip: 'Die Anzahl der Tage bis zur Archivierung wird in den Board-Einstellungen festgelegt. Frag deinen Board-Verwalter, wenn du sie ändern möchtest.',
            dummyTitle1: 'Flyer gedruckt',
            dummyTitle2: 'Brandschutz-Quiz erstellt',
            dummyTitle3: 'Neue Helme verteilt',
            dummyName1: 'Max Müller',
            dummyName2: 'Erika Musterfrau',
            dummyLabel1: 'Dringend',
            dummyLabel2: 'Design',
            dummyLabel3: 'Ausrüstung',
        },
        boardSettings: {
            title: 'Board-Einstellungen',
            sidebarLabel: 'Einstellungen',
            subtitle: 'Spalten, Felder und Zugriff konfigurieren.',
            whatIs: 'Was ist diese Seite?',
            whatIsText: 'Hier konfigurierst du alles rund um ein Board. Du kannst Spalten, Felder, Labels, Zugriffsrechte und Föderation anpassen.',
            whatIsText2: 'Änderungen werden automatisch gespeichert. Du siehst oben rechts, ob gerade gespeichert wird.',
            generalTitle: 'Allgemeine Einstellungen',
            generalText: 'Ganz oben kannst du den Namen, die Beschreibung und das Archivierungs-Verhalten des Boards ändern. Außerdem kannst du den Backlog ein- oder ausschalten.',
            archiveTitle: 'Automatische Archivierung',
            archiveText: 'Die Zahl bei "Tage bis zur Archivierung" bestimmt, wie lange ein fertiges Ticket in der letzten Spalte bleibt. Danach wird es automatisch ins Archiv verschoben.',
            lanesTitle: 'Spalten verwalten',
            lanesText: 'Spalten bestimmen den Ablauf deines Boards von links nach rechts. Jede Spalte hat einen Namen und eine Farbe.',
            lanesText2: 'Mit den Pfeil-Buttons kannst du die Reihenfolge ändern. Mit dem X löschst du eine Spalte.',
            laneMoveTitle: 'Wie werden Tickets zwischen Spalten verschoben?',
            laneMoveText: 'Auf dem Board kannst du Tickets per Drag-and-Drop in jede beliebige Spalte ziehen oder sie über das Menü auf der Karte verschieben.',
            laneMoveText2: 'In der Ticket-Detailansicht zeigt das Spalten-Dropdown nur die benachbarten Spalten an. So behältst du den Überblick.',
            fieldsTitle: 'Benutzerdefinierte Felder',
            fieldsText: 'Erstelle zusätzliche Felder, um Tickets mit weiteren Informationen zu versehen. Jedes Feld hat einen Namen und einen Typ. Ein Pflichtfeld kann auf dem Ticket geändert, aber nicht geleert werden.',
            fieldTypesTitle: 'Welche Feldtypen gibt es?',
            fieldTypesText: 'Je nach Typ sieht das Feld auf dem Ticket anders aus:',
            typeStringDesc: 'Ein einfaches Textfeld für kurze Eingaben.',
            typeNumberDesc: 'Ein Zahlenfeld, zum Beispiel für Stunden oder Stückzahlen.',
            typeBooleanDesc: 'Ein Schalter, der an oder aus sein kann.',
            typeEnumDesc: 'Eine Auswahlliste mit festen Optionen. Du gibst jede Option in eine eigene Zeile ein.',
            typeDateDesc: 'Ein Datumsfeld mit Kalender-Auswahl.',
            typeLaneAssigneeDesc: 'Eine Person, die für eine bestimmte Spalte zuständig ist.',
            federationTitle: 'Föderation',
            federationText: 'Teile ein Board mit Partnerstationen. Für jede Partnerstation legst du den Zugriffsmodus fest und für welchen Mitgliedstyp dort das Board sichtbar ist. Mit "Mitglied" sehen es alle.',
            federationText2: 'Du brauchst die Berechtigung "Board-Föderation", um diese Einstellungen zu ändern.',
            shareModesTitle: 'Zugriffsmodi erklärt',
            shareModesText: 'Jede Partnerstation bekommt einen von zwei Zugriffsmodi:',
            readOnlyDesc: 'Die Partnerstation kann das Board und die Tickets nur ansehen.',
            fullDesc: 'Die Partnerstation kann Tickets erstellen, bearbeiten und kommentieren.',
            autoSaveTitle: 'Automatisches Speichern',
            autoSaveText: 'Änderungen auf dieser Seite werden automatisch gespeichert. Du siehst oben rechts einen kurzen Hinweis, wenn gerade gespeichert wird.',
            tip: 'Änderungen an Spalten wirken sich nur auf neue Tickets aus. Bestehende Tickets bleiben in ihrer aktuellen Spalte.',
            tip2: 'Das Kürzel eines Boards kann nach dem Erstellen nicht mehr geändert werden.',
        },
        procedureOverview: {
            overviewTitle: 'Abläufe',
            overviewSubtitle: 'Checklisten, die Schritt für Schritt abgearbeitet werden.',
            whatIs: 'Was sind Abläufe?',
            whatIsText: 'Ein Ablauf ist eine Checkliste mit Schritten, die nacheinander erledigt werden - zum Beispiel die Aufnahme eines neuen Mitglieds oder die Vorbereitung eines Wettkampfs. In jedem neuen Ablauf geht es um ein Mitglied, und eine Betreuung arbeitet ihn ab. Die meisten Schritte hakt sie ab, manche lassen ein Dokument unterschreiben und haken sich danach selbst ab.',
            pagesTitle: 'Die Seiten in diesem Bereich',
            pagesText: 'In der Liste findest du alle Abläufe. Über „Neuer Ablauf" legst du einen an, in der Detailansicht arbeitest du die Schritte ab. Vorlagen sind Baupläne, aus denen sich immer wieder gleiche Abläufe erzeugen lassen.',
            dependencyTitle: 'Schritte, die aufeinander aufbauen',
            dependencyText: 'Ein Schritt kann von einem anderen abhängen. Solange der frühere Schritt offen ist, bleibt der spätere gesperrt und lässt sich nicht abhaken.',
            tip: 'Kommt derselbe Ablauf öfter vor, bau ihn einmal als Vorlage. Danach ist ein neuer Ablauf zwei Klicks weit weg.',
        },
        procedureList: {
            title: 'Abläufe',
            subtitle: 'Alle Abläufe deiner Wache auf einen Blick.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier stehen alle Abläufe mit Name, Zustand und Fälligkeitsdatum. Ein Klick auf eine Zeile öffnet den Ablauf.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Such über das Feld oben nach einem Namen oder einem Wort aus der Beschreibung.',
            howToStep2: 'Mit den Umschaltern darunter filterst du nach offen, abgeschlossen und nach „Meine".',
            howToStep3: 'Oben rechts legst du mit „Neuer Ablauf" einen neuen an.',
            exampleTitle: 'So sieht die Liste aus',
            exampleText: 'Ein Suchfeld, darunter die Filter, dann eine Zeile pro Ablauf mit farbigem Abzeichen.',
            badgeTitle: 'Die Abzeichen',
            badgeText: 'Orange heißt offen, grün heißt abgeschlossen. Steht daneben ein Datum, ist der Ablauf bis dahin fällig.',
            deleteTitle: 'Löschen',
            deleteText: 'Fährst du mit der Maus über eine Zeile, erscheint rechts ein Papierkorb. Vor dem Löschen fragt die Seite noch einmal nach.',
            aboutMeTitle: 'Über mich',
            aboutMeText: 'Geht es in einem öffentlichen Ablauf um dich oder um eine Person, für die du sorgst, steht er oben unter „Über mich“. Du siehst dort seine öffentlichen Schritte und ihren Stand. Abgehakt werden die Schritte von der Betreuung.',
            tip: 'Der Filter „Meine" zeigt nur Abläufe, die du mit betreust - praktisch, wenn die Liste lang wird.',
        },
        procedureCreate: {
            title: 'Ablauf anlegen und bearbeiten',
            subtitle: 'Name, Mitglied, Betreuung und Schritte festlegen.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Ein neuer Ablauf beginnt mit der Wahl, wie er startet: aus einer Vorlage oder leer. Aus einer Vorlage fragt Ember nur, um wen es geht und bis wann, und nennt den Ablauf nach Vorlage und Person; Schritte, Beschreibung und Betreuung kommen aus der Vorlage. Ein leerer Ablauf öffnet das Formular, das auch beim späteren Bearbeiten erscheint.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Wähle unter „Aus Vorlage erstellen“ eine Vorlage, oder „Leerer Ablauf“, um alles selbst zu schreiben. Auch im Formular lässt sich oben eine Vorlage laden und dann anpassen.',
            howToStep2: 'Trage Name, Beschreibung und ein Fälligkeitsdatum ein und wähle, um wen es im Ablauf geht. Ohne diese Angabe lässt sich ein neuer Ablauf nicht anlegen. Nur bei einem öffentlichen Ablauf sehen die Person und ihre Erziehungsberechtigten ihn unter „Über mich“.',
            howToStep3: 'Lege fest, wer den Ablauf betreut: Gruppen, Mitgliedstypen, Tags oder einzelne Personen. Darunter legst du die Schritte an.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Vier Blöcke untereinander: Vorlage, Details mit der Person, um die es geht, Betreuung und Schritte. Ganz unten Abbrechen und Speichern.',
            itemsTitle: 'Die Schritte',
            itemsText: 'Jeder Schritt hat einen Titel und wahlweise eine Beschreibung. Mit den Pfeilen sortierst du ihn um. Über die Schalter legst du fest, ob die Betreuung den Schritt sieht und selbst abhaken darf.',
            documentTitle: 'Schritte, die ein Dokument unterschreiben lassen',
            documentText: 'Mit dem Schalter „Dokument unterschreiben“ wählst du eine Dokumentvorlage, die das Mitglied oder seine Erziehungsberechtigten unterschreiben. Ist der Schritt an der Reihe, erstellt Ember das Dokument und fragt die Unterschriften an. Der Schritt hakt sich selbst ab, sobald das Dokument unterschrieben, auf Papier bestätigt oder erlassen ist. Ein Dokument auswählen kann nur, wer Dokumente für Mitglieder erstellen darf.',
            fromSignupsTitle: 'Ablauf aus den Anmeldungen',
            fromSignupsText: 'Wer für einen Termin zugesagt hat, muss nicht von Hand abgetippt werden. Im Termin öffnest du den Reiter „Anmeldungen“ und wählst im Menü „Aus den Anmeldungen“ den Eintrag „Ablauf aus den Anmeldungen“. Für jede zugesagte Person entsteht ein eigener Ablauf, in dem es um sie geht. Das Fälligkeitsdatum ist der Termin selbst.',
            fromSignupsTemplateText: 'Eine Vorlage ist dabei nötig, denn die Schritte kommen aus ihr: eine Namensliste ohne Aufgaben hilft niemandem. Hat deine Wache noch keine Vorlage, weist der Dialog darauf hin und du legst zuerst unter Abläufe > Vorlagen eine an.',
            fromSignupsSharedText: 'Wer die Abläufe betreut, wählst du im Dialog einmal für alle. Vorbelegt ist die Betreuung aus der Vorlage. Die einzeln genannten Personen bekommen eine Benachrichtigung, nicht eine pro Ablauf. Gibt es für den Termin schon Abläufe aus den Anmeldungen, weist der Dialog darauf hin, listet sie auf und öffnet auf Wunsch den ersten. Neu anlegen geht trotzdem.',
            editTitle: 'Beim Bearbeiten',
            editText: 'Bearbeitest du einen bestehenden Ablauf, fehlt die Vorlagen-Auswahl und die Schaltfläche unten heißt „Speichern". Schon abgehakte Schritte bleiben abgehakt.',
            tip: 'Formuliere jeden Schritt als eine Tätigkeit, zum Beispiel „Schlüssel übergeben". Dann weiß jede Person sofort, was zu tun ist.',
        },
        procedureDetail: {
            title: 'Ablauf abarbeiten',
            subtitle: 'Schritte abhaken und den Ablauf abschließen.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier arbeitest du einen Ablauf ab. Oben stehen Zustand, Beschreibung, Fälligkeit und die Person, um die es geht, darunter die Betreuung, ein Fortschrittsbalken und die Liste der Schritte.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Hake einen Schritt über das Kästchen links ab. Erledigte Schritte werden grün.',
            howToStep2: 'Schreib bei Bedarf eine Notiz an den Schritt - sie wird beim Verlassen des Feldes gespeichert.',
            howToStep3: 'Sind alle Schritte erledigt, schließe den Ablauf oben rechts ab.',
            exampleTitle: 'So sieht der Fortschritt aus',
            exampleText: 'Ein Balken mit der Zahl der erledigten Schritte, darunter eine Karte pro Schritt.',
            lockedTitle: 'Gesperrte Schritte',
            lockedText: 'Hängt ein Schritt von einem anderen ab, ist er grau und nicht anklickbar, solange der frühere Schritt offen ist. Ein Hinweis nennt dir, worauf er wartet.',
            resolveTitle: 'Abschließen und wieder öffnen',
            resolveText: 'Mit der grünen Schaltfläche schließt du den Ablauf ab, mit der roten öffnest du ihn wieder. Beides fragt vorher noch einmal nach. Ein rotes Abzeichen zeigt, dass der Ablauf überfällig ist.',
            documentTitle: 'Schritte mit Dokument',
            documentText: 'Ein Schritt, der ein Dokument unterschreiben lässt, hat kein Kästchen. Stattdessen steht dort, wie weit die Unterschriften sind, etwa „Wartet auf Unterschriften (1 von 2 erledigt)“. Ein Verweis führt zum Dokument, und wer Unterschriften vor Ort sammeln darf, kann von hier aus unterschreiben lassen. Fehlt das Dokument noch, wurden die Unterschriften noch nicht angefragt, wurde die Anfrage zurückgenommen oder das Einverständnis zurückgezogen, fragt „Erneut anfragen“ noch einmal an. Das darf, wer Abläufe bearbeitet und Dokumente für Mitglieder erstellen darf.',
            aboutTitle: 'Für die Person, um die es geht',
            aboutText: 'Die Person, um die es im Ablauf geht, und ihre Erziehungsberechtigten sehen die öffentlichen Schritte und ihren Stand, aber nicht die Notizen der Betreuung. Die Dokumente unterschreiben sie bei ihren offenen Unterschriften, zu denen „Jetzt unterschreiben“ am Schritt führt. Zieht jemand eine Unterschrift zurück, ist der Schritt wieder offen; war der Ablauf schon abgeschlossen, erfährt das, wer ihn abgeschlossen hat.',
            fromEventTitle: 'Abläufe zu einem Termin',
            fromEventText: 'Stammt der Ablauf aus den Anmeldungen eines Termins, steht oben neben der Fälligkeit ein Verweis „Zum Termin am …“. Er führt zurück auf genau den Termin, für den vorbereitet wird.',
            tip: 'Nutze die Notiz für Dinge, die vom Plan abweichen - beim nächsten Mal weiß dann jede Person, warum.',
        },
        procedureTemplates: {
            title: 'Ablauf-Vorlagen',
            subtitle: 'Baupläne für immer wiederkehrende Abläufe.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier stehen alle Vorlagen. Aus einer Vorlage entsteht mit einem Klick ein fertiger Ablauf mit allen Schritten. Vorlagen selbst werden nie abgehakt.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke oben rechts auf „Neue Vorlage" und gib ihr einen Namen.',
            howToStep2: 'Nach dem Anlegen öffnet sich die Vorlage, damit du die Schritte einträgst.',
            howToStep3: 'Der Umschalter oben links blendet archivierte Vorlagen wieder ein.',
            exampleTitle: 'So sieht die Liste aus',
            exampleText: 'Der Umschalter für Archiviertes, darunter eine Zeile pro Vorlage.',
            archiveTitle: 'Archivieren statt löschen',
            archiveText: 'Eine Vorlage, die ihr nicht mehr braucht, wird archiviert. Sie verschwindet aus der Auswahl beim Anlegen, bereits erzeugte Abläufe bleiben unverändert.',
            tip: 'Gib Vorlagen sprechende Namen wie „Neues Mitglied aufnehmen". Beim Anlegen siehst du nur den Namen.',
        },
        procedureTemplateEdit: {
            title: 'Vorlage bearbeiten',
            subtitle: 'Die Schritte einer Vorlage festlegen.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier baust du die Schritte einer Vorlage. Alles, was du hier einträgst, landet später in jedem Ablauf, der aus dieser Vorlage entsteht.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Mit „Schritt hinzufügen" legst du einen Schritt mit Titel und Beschreibung an.',
            howToStep2: 'Über den Stift änderst du Name und Beschreibung der Vorlage selbst.',
            howToStep3: 'Der Zurück-Pfeil bringt dich zur Vorlagenliste.',
            exampleTitle: 'So sieht das Schritt-Fenster aus',
            exampleText: 'Titel, Beschreibung, Schalter für die Sichtbarkeit und das Abhaken und darunter „Dokument unterschreiben“.',
            dependencyTitle: 'Abhängigkeiten',
            dependencyText: 'Bei jedem Schritt kannst du festlegen, welche anderen Schritte vorher erledigt sein müssen. Im fertigen Ablauf bleibt der Schritt dann so lange gesperrt.',
            togglesTitle: 'Die Schalter',
            togglesText: '„Öffentlich" heißt: Die Betreuung sieht den Schritt. „Nutzer zugewiesen" heißt: Sie darf ihn auch selbst abhaken. Ohne diesen Schalter hakt nur ab, wer Abläufe bearbeiten darf.',
            documentTitle: 'Dokument unterschreiben',
            documentText: 'Ein Schritt kann statt eines Hakens ein Dokument unterschreiben lassen. Schalte dafür „Dokument unterschreiben“ ein und wähle eine Dokumentvorlage, die das Mitglied oder seine Erziehungsberechtigten unterschreiben. Vorlagen für Termine stehen nicht zur Wahl.',
            partyTitle: 'Betreuung der Vorlage',
            partyText: 'Über den Schritten legst du fest, wer Abläufe aus dieser Vorlage betreut. Jeder neue Ablauf übernimmt diese Betreuung, du kannst sie dort aber noch ändern.',
            tip: 'Baue Abhängigkeiten nur da ein, wo die Reihenfolge wirklich zählt. Zu viele Sperren machen einen Ablauf zäh.',
        },
        federatedBoardView: {
            title: 'Board einer Partnerwache',
            subtitle: 'Ein geteiltes Board ansehen und mitarbeiten.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier siehst du ein Board, das eine Partnerwache mit euch teilt. Es sieht aus wie ein eigenes Board: Spalten nebeneinander, Karten darin. Unter dem Kopf steht, von welcher Wache es kommt.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke eine Karte an, um das Ticket zu öffnen.',
            howToStep2: 'Hast du Vollzugriff, ziehst du Karten in eine andere Spalte oder an eine andere Stelle. Dasselbe geht über das Menü oben rechts auf jeder Karte, auch mit der Tastatur.',
            howToStep3: 'Über das Suchfeld oben rechts findest du Tickets nach Text oder Nummer.',
            exampleTitle: 'So sieht der Kopf der Seite aus',
            exampleText: 'Links Zurück-Pfeil, Board-Name und Kürzel, dazu das Abzeichen für den Zugriff. Rechts Suche und Schaltflächen.',
            accessTitle: 'Nur Lesen oder Vollzugriff',
            accessText: 'Ein blaues Auge heißt: Du darfst nur schauen. Ein grüner Stift heißt: Du darfst Tickets anlegen, verschieben und bearbeiten. Nur bei Vollzugriff erscheint die Schaltfläche zum Erstellen.',
            overrideTitle: 'Zugriff zusätzlich einschränken',
            overrideText: 'Board-Verwalter deiner Wache sehen eine Schaltfläche mit Schild-Symbol. Damit lässt sich festlegen, wer bei euch dieses geteilte Board überhaupt öffnen darf. Erweitern lässt sich der Zugriff damit nie.',
            tip: 'Auf dem Handy stehen die Spalten untereinander statt nebeneinander - wische einfach nach unten.',
        },
        federatedTicketDetail: {
            title: 'Ticket einer Partnerwache',
            subtitle: 'Ein einzelnes Ticket auf einem geteilten Board.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Das ist die Detailansicht eines Tickets auf einem geteilten Board. Sie sieht genauso aus wie bei euren eigenen Tickets: Beschreibung, Zustand, Priorität, Checklisten, Kommentare und Verlauf.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Lies die Beschreibung und schau in die Kommentare, was schon besprochen wurde.',
            howToStep2: 'Bei Vollzugriff kannst du Zustand, Priorität und Text ändern und selbst kommentieren. Deine eigenen Kommentare kannst du dort auch ändern und löschen.',
            howToStep3: 'Der Zurück-Pfeil bringt dich auf das Board der Partnerwache zurück.',
            readOnlyTitle: 'Wenn du nur lesen darfst',
            readOnlyText: 'Teilt die Partnerwache das Board nur zum Lesen, sind alle Felder und Schaltflächen ausgeblendet. Du siehst dann den Stand, kannst aber nichts verändern.',
            detailTitle: 'Ausführlich erklärt',
            detailText: 'Wie eine Ticket-Seite im Einzelnen aufgebaut ist, steht in der Hilfe zu euren eigenen Tickets. Auf einem geteilten Board gilt genau dasselbe.',
            tip: 'Schreib bei geteilten Tickets dazu, für welche Wache du sprichst - auf der anderen Seite lesen Leute mit, die dich nicht kennen.',
        },
        federatedEventGroup: {
            title: 'Terminreihe einer Partnerwache',
            subtitle: 'Eine geteilte Terminreihe ansehen und sich anmelden.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Partnerwachen können ganze Terminreihen mit euch teilen, etwa die Jugendflamme. Hier stehen die Termine nach Blöcken, und neben jedem Block steht, wie viele Termine mindestens gewählt werden müssen.',
            signUpTitle: 'Anmelden',
            signUpText: 'Die Anmeldung gilt für die ganze Terminreihe und geht an die Partnerwache. Es gelten ihre Vorgaben, Plätze und ihr Anmeldeschluss. Verwaltest du weitere Personen, etwa deine Kinder, meldest du sie hier genauso an.',
            partsText: 'Einzelne Termine einer Terminreihe nehmen keine eigene Anmeldung an. Auf der Seite eines Termins führt der Balken oben hierher.',
            signingText: 'Verlangt die Partnerwache Unterschriften, etwa für eine Einverständniserklärung, landen die Dokumente nach der Anmeldung bei deinen offenen Aufgaben, einmal für jeden gewählten Termin. Du unterschreibst sie hier bei deiner eigenen Wache.',
            commentsTitle: 'Kommentare',
            commentsText: 'Unten steht der Kommentarbereich der Terminreihe. Was du dort schreibst, liest die Partnerwache und alle, die ihre Terminreihe sehen. Deine eigenen Kommentare kannst du ändern und löschen.',
            placesTitle: 'Selbst entscheiden',
            placesText: 'Hat die Partnerwache eurer Wache die Entscheidung überlassen, steht über den Anmeldungen, dass ihr selbst entscheidet und, falls festgelegt, wie viele Plätze ihr für die ganze Terminreihe habt. Eine neue Anmeldung wartet dann, bis jemand bei euch sie bestätigt.',
            confirmText: 'Wer bei euch Anmeldungen verwaltet, bestätigt eine wartende Anmeldung mit „Bestätigen“. Sind eure Plätze schon vergeben, lehnt die Partnerwache das ab, und die Anmeldung wartet weiter. Ist die Terminreihe voll, kommt die Anmeldung auf die Nachrückliste.',
            toldTitle: 'Nachrichten',
            toldText: 'Bestätigt die Partnerwache eine Anmeldung, lehnt sie ab, setzt sie auf die Nachrückliste oder rückt jemand nach, bekommen die Person und wer sich um sie kümmert eine Nachricht. Bestätigt eure Wache selbst, kommt dieselbe Nachricht.',
            examplePlaces: 'Eure Wache entscheidet selbst, wer von euch mitkommt: 3 Plätze für die ganze Terminreihe stehen euch zu.',
            exampleMember: 'Mara Seeger',
            tip: 'Ob ihr selbst entscheidet und wie viele Plätze ihr habt, legt die Partnerwache fest. Fragt dort nach, wenn ihr mehr Plätze braucht.',
        },
        federatedEventDetail: {
            title: 'Termin einer Partnerwache',
            subtitle: 'Einen geteilten Termin ansehen und sich anmelden.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Partnerwachen können Termine mit euch teilen - zum Beispiel eine gemeinsame Übung. Hier siehst du alle Angaben dazu und kannst dich anmelden, wenn eine Anmeldung verlangt wird.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Oben stehen Titel, Zeit, Ort und die weiteren Angaben der Partnerwache.',
            howToStep2: 'Verlangt der Termin eine Anmeldung, wähle darunter die Person aus und melde sie an. Braucht er keine Anmeldung, aber eine Unterschrift, steht dort stattdessen die „Vereinbarung der Partnerwache".',
            howToStep3: 'Ganz unten kannst du mitreden - Kommentare sehen beide Wachen.',
            registrationTitle: 'Anmelden und abmelden',
            registrationText: 'Verwaltest du weitere Personen, etwa deine Kinder, kannst du sie hier auswählen und für sie anmelden. Eine Anmeldung lässt sich mit derselben Schaltfläche wieder zurücknehmen.',
            questionsText: 'Stellt die Partnerwache Fragen zur Anmeldung, beantwortest du sie beim Anmelden, genauso wie bei einem Termin der eigenen Wache. Pflichtfragen müssen beantwortet sein. Fragen, bei denen man ein Mitglied der Partnerwache auswählt, werden euch nicht gestellt.',
            fullText: 'Sind alle Plätze des Termins belegt, steht „Voll“ neben der Anmeldung, und die Schaltfläche heißt „Auf die Nachrückliste“. Wird ein Platz frei, rückst du von selbst nach.',
            signingTitle: 'Dokumente unterschreiben',
            signingText: 'Verlangt die Partnerwache für den Termin ein Dokument mit Unterschrift, etwa eine Einverständniserklärung, wird es bei der Anmeldung in die Dokumente der angemeldeten Person gelegt, und die Anmeldung endet auf dem Schritt „Dokumente für die Partnerwache unterschreiben". Unterschrieben wird hier bei der eigenen Wache, mit derselben Bestätigung wie bei allen anderen Unterschriften. Offene Unterschriften stehen danach bei den Aufgaben.',
            signingCopyText: 'Das versiegelte Exemplar geht danach an die Partnerwache, eine Kopie bleibt in den eigenen Dokumenten. Wer sich wieder abmeldet, für den werden die offenen Unterschriften zurückgezogen; schon Unterschriebenes bleibt erhalten.',
            signingAgreementText: 'Braucht der Termin keine Anmeldung, wählst du unter „Vereinbarung der Partnerwache" die Person aus und tippst auf „Online unterschreiben". Das Dokument kommt in ihre Dokumente und wird hier unterschrieben. Die Unterschrift gilt bei der Partnerwache als Zusage.',
            signingWithdrawText: 'Eine Unterschrift lässt sich auch hier mit „Unterschrift widerrufen" zurücknehmen. Das unterschriebene Dokument bleibt als Nachweis erhalten, der Widerruf wird versiegelt vermerkt und geht an die Partnerwache, die ihn ebenfalls aufbewahrt. Bist du für einen kommenden Tag noch angemeldet, wird die Unterschrift neu angefragt.',
            signingLaterText: 'Fügt die Partnerwache nach deiner Anmeldung ein Dokument hinzu, wird es dir für die kommenden Tage genauso zum Unterschreiben gegeben wie bei der Anmeldung. Nimmt sie ein Dokument weg, werden die offenen Unterschriften dafür zurückgezogen. Schon Unterschriebenes bleibt erhalten, und vergangene Tage ändern sich nicht.',
            toldText: 'Entscheidet die Partnerwache über eine Anmeldung, bekommen die Person und wer sich um sie kümmert eine Nachricht: beim Bestätigen, beim Ablehnen, beim Setzen auf die Nachrückliste und beim Nachrücken.',
            confirmOwnText: 'Hat die Partnerwache eurer Wache die Entscheidung überlassen, steht bei der Anmeldung, wie viele Plätze ihr habt. Wer bei euch Anmeldungen verwaltet, bestätigt eine wartende Anmeldung dann hier mit „Bestätigen“, und die Person bekommt dieselbe Nachricht.',
            visibleTitle: 'Nur was geteilt wurde',
            visibleText: 'Du siehst nur die Angaben, die die Partnerwache als öffentlich markiert hat. Interne Notizen der anderen Wache bleiben verborgen.',
            tip: 'Der Zurück-Pfeil bringt dich zur Liste der anstehenden Termine, in der geteilte Termine mit dem Namen der Partnerwache stehen.',
        },
        federatedNewsDetail: {
            title: 'Neuigkeit einer Partnerwache',
            subtitle: 'Einen geteilten Beitrag lesen und kommentieren.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier steht eine Neuigkeit, die eine Partnerwache mit euch geteilt hat. Über dem Namen der schreibenden Person siehst du ein Abzeichen, das den Beitrag als geteilt kennzeichnet.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Lies den Beitrag wie jede andere Neuigkeit.',
            howToStep2: 'Schreib unten einen Kommentar oder antworte jemandem.',
            howToStep3: 'Der Zurück-Pfeil bringt dich zur Liste der Neuigkeiten.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Titel, darunter das Abzeichen der Partnerwache mit Name und Datum, dann der Text.',
            editTitle: 'Bearbeiten geht nicht',
            editText: 'Der Beitrag gehört der Partnerwache. Deshalb gibt es hier keine Schaltflächen zum Bearbeiten oder Löschen - nur dort, wo er geschrieben wurde.',
            tip: 'Kommentare unter geteilten Beiträgen sehen auch die Mitglieder der anderen Wache.',
        },
        federatedQuizCatalog: {
            title: 'Fragenkatalog einer Partnerwache',
            subtitle: 'Einen geteilten Katalog ansehen und übernehmen.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier siehst du einen Fragenkatalog, den eine Partnerwache mit euch teilt: die Kategorien und wie viele Fragen darin stecken.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke in der Katalogliste auf einen Eintrag mit dem Abzeichen einer Partnerwache.',
            howToStep2: 'Mit "Auf meine Wache kopieren" legst du eine eigene Kopie an, die du frei bearbeiten und für Tests nutzen kannst.',
            editTitle: 'Bearbeiten geht nicht',
            editText: 'Der Katalog gehört der Partnerwache. Ohne Kopie kannst du ihn weder ändern noch in einem eigenen Test einsetzen.',
            tip: 'Die Kopie ist unabhängig vom Original. Spätere Änderungen der Partnerwache landen nicht automatisch bei dir.',
        },
        federatedProtocol: {
            title: 'Prüfungsbogen einer Partnerwache',
            subtitle: 'Einen geteilten Prüfungsbogen ansehen und übernehmen.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier siehst du einen Prüfungsbogen, den eine Partnerwache mit euch teilt - mit allen Abschnitten und den Punkten je Prüfpunkt.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke in der Liste der Prüfungsbögen auf einen Eintrag mit dem Abzeichen einer Partnerwache.',
            howToStep2: 'Mit "Auf meine Wache kopieren" legst du eine eigene Kopie an, mit der du Prüfungen durchführen kannst.',
            editTitle: 'Bearbeiten geht nicht',
            editText: 'Der Prüfungsbogen gehört der Partnerwache. Prüfungen kannst du erst mit einer eigenen Kopie starten.',
            tip: 'Die Kopie ist unabhängig vom Original. Spätere Änderungen der Partnerwache landen nicht automatisch bei dir.',
        },
        federatedKbFile: {
            title: 'Datei einer Partnerwache',
            subtitle: 'Eine geteilte Wiki-Datei lesen und kommentieren.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Hier steht eine Wiki-Datei, die eine Partnerwache mit euch geteilt hat. Ein Abzeichen mit dem Namen der Wache kennzeichnet sie als geteilt.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke im Wiki auf eine geteilte Datei oder auf einen Suchtreffer mit dem Abzeichen einer Partnerwache.',
            howToStep2: 'Lies den Inhalt und schreib unten einen Kommentar oder antworte jemandem.',
            howToStep3: 'Mit "In meine Wache kopieren" legst du eine eigene Kopie an, die du frei bearbeiten kannst.',
            editTitle: 'Bearbeiten geht nicht',
            editText: 'Die Datei gehört der Partnerwache. Deshalb gibt es hier keine Schaltflächen zum Bearbeiten, für Tags oder für den Versionsverlauf.',
            limitTitle: 'Nicht jede Datei lässt sich anzeigen',
            limitText: 'Partnerwachen geben nur Text- und Markdown-Inhalte heraus. Bei PDFs, Bildern und Präsentationen siehst du stattdessen einen Hinweis; kopiere die Datei in deine Wache, um sie zu öffnen.',
            tip: 'Kommentare unter geteilten Dateien sehen auch die Mitglieder der anderen Wache.',
        },
        federatedBoards: {
            title: 'Föderierte Boards',
            sidebarLabel: 'Föderierte Boards',
            subtitle: 'Boards von Partnerstationen einsehen und nutzen.',
            whatIs: 'Was sind föderierte Boards?',
            whatIsText: 'Föderierte Boards sind Kanban-Boards, die von Partnerstationen mit deiner Wache geteilt werden. So könnt ihr gemeinsam Aufgaben verfolgen oder den Fortschritt der anderen Wache sehen.',
            accessTitle: 'Zugriffsmodi',
            accessText: 'Jedes geteilte Board hat einen Zugriffsmodus, der festlegt, was du damit machen darfst:',
            accessReadOnly: 'Nur Lesen - Du kannst das Board und alle Tickets ansehen, aber nichts ändern.',
            accessFull: 'Vollzugriff - Du kannst Tickets erstellen, bearbeiten, verschieben und kommentieren.',
            overviewTitle: 'Boards entdecken',
            overviewText: 'Auf der Übersichtsseite siehst du alle Boards, die von Partnerstationen geteilt werden. Die Boards sind nach der jeweiligen Partnerstation gruppiert.',
            overviewBadge: 'Jedes Board zeigt ein kleines Symbol mit dem Zugriffsmodus: ein Schloss für "Nur Lesen" oder ein Stift-Symbol für "Vollzugriff".',
            bookmarkTitle: 'Lesezeichen setzen',
            bookmarkText: 'Klicke auf den Stern neben einem Board, um ein Lesezeichen zu setzen. Gemerkte Boards erscheinen direkt in deiner Seitenleiste, damit du sie schnell erreichen kannst.',
            bookmarkRemove: 'Klicke erneut auf den Stern, um das Lesezeichen zu entfernen.',
            exampleTitle: 'So sieht die Übersicht aus',
            restrictionsTitle: 'Zugriffseinschränkungen',
            restrictionsText: 'Euer Board-Verwalter kann den Zugriff auf föderierte Boards zusätzlich einschränken. Diese lokalen Einschränkungen können den Zugriff nur weiter begrenzen, nie erweitern.',
            tip: 'Wenn ein geteiltes Board plötzlich verschwindet, wurde es vermutlich von der Partnerwache nicht mehr geteilt.',
            dummyStation1: 'JF Musterstadt',
            dummyBoard1: 'Übungen planen',
            dummyBoard1Key: 'UEB',
        },
        knowledgeModuleOverview: {
            overviewTitle: 'Wiki',
            overviewSubtitle: 'Wissen teilen und organisieren.',
            whatIs: 'Was ist das Wiki?',
            whatIsText: 'Das Wiki ist eine digitale Bibliothek für deine Wache. Hier kannst du Dokumente, Anleitungen, Videos und andere Dateien speichern und mit allen Mitgliedern teilen.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Die Hauptansicht mit allen Ordnern und Dateien, den Texteditor zum Bearbeiten von Artikeln und geteilte Inhalte von Partnerwachen.',
            overviewTip: 'Nutze Ordner, um deine Inhalte übersichtlich zu strukturieren - zum Beispiel nach Themen oder Ausbildungsabschnitten.',
        },
        kb: {
            title: 'Wiki',
            subtitle: 'Wissen teilen und organisieren',
            whatIs: 'Was ist das Wiki?',
            whatIsText: 'Das Wiki ist eine Bibliothek für deine Station. Hier kannst du Dokumente, Anleitungen, Videos und andere Dateien organisieren und mit allen Mitgliedern teilen.',
            browsingTitle: 'Dateien durchsuchen',
            browsingText: 'Das Wiki ist wie ein Dateibrowser aufgebaut. Du siehst Ordner und Dateien als Kacheln. Klicke auf einen Ordner, um ihn zu öffnen. Klicke auf eine Datei, um sie anzuzeigen.',
            breadcrumbText: 'Oben siehst du den Pfad zum aktuellen Ordner. Klicke auf einen Ordnernamen, um dorthin zurückzuspringen.',
            viewToggleText: 'Mit dem Ansicht-Button wechselst du zwischen Kachel- und Listenansicht.',
            actionsMenuTitle: 'Aktionen an einem Eintrag',
            actionsMenuText: 'Fährst du mit der Maus über einen Eintrag, erscheint ein Menü mit den Aktionen, die du dort ausführen darfst - Bearbeiten, Sichtbarkeit, Als PDF herunterladen und Löschen. Steht dir nur eine Aktion zu, siehst du statt des Menüs direkt den passenden Button.',
            visibilityTitle: 'Wer einen Eintrag sehen darf',
            visibilityText: 'Wer etwas sehen darf, steht nicht im Bearbeiten-Dialog, sondern hat mit "Sichtbarkeit" einen eigenen Punkt im Menü eines Eintrags. Dort legst du fest, für welche Rollen, Gruppen und Tags er gedacht ist und ob er im öffentlichen Wiki steht. Ist das öffentliche Wiki eurer Wache aus, siehst du das an dieser Stelle und wo es eingeschaltet wird.',
            eyesTitle: 'Die Augen auf den Kacheln',
            eyesText: 'Ein grünes Auge heißt: dieser Eintrag steht im öffentlichen Wiki. Ein gelbes heißt: er ist geteilt, aber nicht mit allen, also mit bestimmten Partnerwachen oder nur für bestimmte Rollen. Kein Auge heißt, dass ihn alle in eurer Wache sehen und sonst niemand. Ein Schloss zeigt weiterhin, dass ihn nicht jede Rolle bei euch öffnen darf.',
            favouritesTitle: 'Favoriten',
            favouritesText: 'Markiere Dateien und Ordner als Favorit mit dem Stern, in den Aktionen einer Kachel oder oben in einer geöffneten Datei. Das geht auch mit dem, was eine Partnerwache mit euch teilt. Deine Favoriten findest du im Ordner „Favoriten“ auf der Startseite des Wikis, und nur du siehst sie.',
            createMenuTitle: 'Inhalte erstellen (Verwalter)',
            createMenuText: 'Als Verwalter siehst du oben ein Menü zum Erstellen neuer Inhalte:',
            createFolder: 'Neuer Ordner - Erstelle einen Unterordner.',
            createMarkdown: 'Neuer Artikel - Text zum Schreiben und Bearbeiten im Browser.',
            createUpload: 'Datei hochladen - Lade ein PDF, Bild oder andere Datei hoch.',
            createYoutube: 'YouTube-Video - Bette ein YouTube-Video ein.',
            createLink: 'Link - Speichere einen Weblink als Datei.',
            editingTextFixed: 'Artikel und Textdateien bearbeitest du auf der Datei-Detailseite. Klicke dort auf Bearbeiten. Jede Speicherung erzeugt eine neue Version.',
            moveTitle: 'Einträge verschieben',
            moveText: 'Über „Verschieben" im Aktionsmenü eines Ordners oder einer Datei suchst du dir einen neuen Platz im Wiki aus, über beliebig viele Ebenen und auch ganz nach oben. Ein Ordner nimmt alles mit, was in ihm liegt, und die Links auf die Einträge bleiben gültig.',
            moveRightsText: 'Verschieben verlangt Vollzugriff auf den Eintrag und das Recht, im Zielordner etwas anzulegen. Der Grund: der neue Ordner entscheidet, wer den Eintrag künftig sieht.',
            movePreviewText: 'Der Dialog zeigt vorher, wie weit der Eintrag am neuen Platz sichtbar ist, damit nichts unbemerkt im öffentlichen Wiki oder bei Partnerwachen landet. Ein Ordner, der in sich selbst wandern soll, ein Name, den es im Zielordner schon gibt, und eine Freigabe, die weiter reicht als der Zielordner, werden abgelehnt und beim Namen genannt.',
            selectionTitle: 'Mehrere Einträge auf einmal',
            selectionText: 'Mit „Mehrere auswählen" bekommt jeder Eintrag im geöffneten Ordner ein Kästchen. Mit gedrückter Umschalttaste markierst du eine ganze Strecke auf einmal. Ordner und Dateien lassen sich gemischt markieren. In den Suchergebnissen gibt es das nicht, dort fehlt der Ordnerweg, der über die Rechte entscheidet.',
            selectionMove: 'Verschieben: bringt die ganze Auswahl in einen Ordner.',
            selectionTags: 'Taggen: fügt Tags hinzu oder entfernt sie. Vorhandene Tags bleiben erhalten.',
            selectionDelete: 'Löschen: legt die ganze Auswahl in den Papierkorb. Vorher zeigt der Dialog, wie viele Einträge das wirklich sind, den Inhalt der markierten Ordner eingerechnet.',
            selectionPartialText: 'Was geht, wird getan. Einträge, bei denen es nicht geht, werden danach beim Namen genannt, mit dem Grund dafür. Bei sehr vielen wird die Meldung gekürzt und zeigt, wie viele weitere es waren.',
            trashTitle: 'Papierkorb',
            trashText: 'Gelöschtes ist nicht sofort fort. Es wandert in den Papierkorb, den du über das Mülleimer-Symbol über der Liste erreichst, und lässt sich von dort mit einem Klick zurückholen.',
            trashWhoSees: 'Du siehst darin genau die Einträge, die du auch löschen durftest. Niemand muss um Hilfe bitten, um den eigenen Fehlgriff zurückzunehmen.',
            trashFolders: 'Ein gelöschter Ordner steht als eine Zeile darin, nicht mit jedem Stück daraus einzeln. Beim Wiederherstellen kommt sein ganzer Inhalt mit.',
            trashStorage: 'Der Kopf der Ansicht zeigt, wie viel Speicher der Papierkorb noch belegt. Die Dateien liegen ja noch, also zählen sie weiter gegen den Platz der Wache. Der Knopf daneben leert ihn sofort.',
            trashRetentionText: 'Nach einer festgelegten Zeit, standardmäßig 30 Tagen, wird der Inhalt von selbst endgültig gelöscht. Wie lange das ist, stellt der Betreiber der Instanz ein.',
            fileTypesTitle: 'Unterstützte Dateitypen',
            markdownDesc: 'Formatierte Texte mit Überschriften, Listen, Tabellen und mehr. Können direkt bearbeitet werden.',
            pdfDesc: 'PDF-Dokumente werden direkt in der Seite angezeigt.',
            textFiles: 'Textdateien',
            textDesc: 'Einfache Textdateien werden als formatierten Text angezeigt.',
            images: 'Bilder',
            imagesDesc: 'Bilder werden direkt angezeigt (PNG, JPG, GIF, WebP).',
            youtubeDesc: 'YouTube-Videos können eingebettet und direkt abgespielt werden.',
            presentations: 'Präsentationen',
            presentationsDesc: 'PowerPoint- und OpenDocument-Präsentationen (.pptx, .ppt, .odp) werden automatisch in ein PDF umgewandelt und können direkt angezeigt und präsentiert werden.',
            editingTitle: 'Inhalte bearbeiten',
            versionsTitle: 'Versionsverlauf',
            versionsText: 'Jede Änderung an einem Artikel wird als Version gespeichert. Du kannst ältere Versionen ansehen und bei Bedarf wiederherstellen.',
            searchTitle: 'Suche',
            searchText: 'Nutze die Suchleiste oben, um in allen Dateien nach Begriffen zu suchen. Die Suche durchsucht den Inhalt aller Artikel und Textdateien.',
            tip: 'Tipp: Nutze Ordner, um deine Inhalte übersichtlich zu organisieren - z.B. nach Themen oder Ausbildungsabschnitten.',
            editor: {
                title: 'Texteditor',
                subtitle: 'Texte formatieren und gestalten',
                whatIs: 'Was ist der Texteditor?',
                whatIsText: 'Der Texteditor ist ein Rich-Text-Editor, mit dem du Artikel im Wiki bearbeiten kannst. Du siehst den formatierten Text direkt beim Schreiben - wie in einem Textverarbeitungsprogramm.',
                toolbarTitle: 'Werkzeugleiste',
                toolbarText: 'Oben im Editor findest du Buttons für alle Formatierungen. Fahre mit der Maus über einen Button, um zu sehen, was er macht.',
                formattingTitle: 'Textformatierung',
                formattingText: 'Du kannst Text fett, kursiv, unterstrichen, durchgestrichen oder als Code markieren. Markiere dazu den Text und klicke auf den passenden Button - oder nutze die Schnellformatierung, die bei markiertem Text erscheint.',
                headingsTitle: 'Überschriften',
                headingsText: 'Es gibt drei Überschriftenebenen (H1, H2, H3) und normalen Absatztext (P). Klicke auf den passenden Button, um die aktuelle Zeile umzuwandeln.',
                colorTitle: 'Farben',
                colorText: 'Textfarbe und Hervorhebung bieten eine Auswahl fertiger Farben. Jede andere Farbe gibst du als Hex-Code ein, etwa #1a2b3c oder kurz #abc, und bestätigst mit Enter, oder du wählst sie im Farbwähler daneben. Das Kreuz nimmt die Farbe wieder weg. Seiten, Artikel und PDFs zeigen die Farbe genauso.',
                sizeTitle: 'Schriftgröße',
                sizeText: 'Markierte Wörter bekommen über den Button für die Schriftgröße eine eigene Größe in Punkt (pt), '
                    + 'als ganze Zahl von 5 bis 72. Steht nur der Cursor in einem Wort, gilt die Größe für dieses Wort. '
                    + 'Das Feld beginnt bei der Größe, in der die Wörter gerade stehen, und die Pfeile zählen von dort '
                    + 'weiter. Jede Größe gilt sofort, ob getippt oder mit den Pfeilen gezählt; Enter schließt das '
                    + 'Feld. Ein leeres Feld '
                    + 'oder „Normale Größe“ gibt den Wörtern die normale Größe zurück. Seiten, Artikel und PDFs zeigen '
                    + 'die Wörter in derselben Größe. Texte, deren Größen noch in Pixeln stehen, zeigt der Editor in '
                    + 'Punkt an, ein Pixel als drei Viertel eines Punkts, und speichert sie beim nächsten Mal in Punkt.',
                spacingTitle: 'Abstände',
                spacingText: 'Der Button „Abstände“ bietet zwei Listen. Die Zeilenhöhe gilt für den Absatz oder die '
                    + 'Überschrift, in der der Cursor steht, oder für alle markierten: 1-fach, 1,15-fach, 1,5-fach '
                    + 'oder 2-fach. Der Zeichenabstand gilt für die markierten Wörter oder das Wort am Cursor: eng, '
                    + 'weit, weiter oder sehr weit. „Normal“ nimmt die Einstellung wieder weg. Seiten, Artikel und '
                    + 'PDFs zeigen beides genauso. In einer Tabelle gibt es keine eigene Zeilenhöhe.',
                alignTitle: 'Ausrichtung',
                alignText: 'Mit den vier Ausrichtungs-Buttons stellst du den Absatz oder die Überschrift, in der der Cursor steht, linksbündig, zentriert, rechtsbündig oder in den Blocksatz. Hast du mehrere Absätze markiert, gilt die Ausrichtung für alle. Die Seite, der Artikel und das PDF zeigen den Text genauso. In einer Tabelle gibt es keine Ausrichtung.',
                listsTitle: 'Listen und Zitate',
                listsText: 'Erstelle Aufzählungen (Punkte), nummerierte Listen, Zitate oder Codeblöcke. Mit dem Minus-Button fügst du eine horizontale Trennlinie ein.',
                linksTitle: 'Links und Medien',
                linksText: 'Füge Links, hervorgehobenen Text, Tabellen oder YouTube-Videos ein. Bei Dateien im Wiki kannst du auch Bilder direkt hochladen. '
                    + 'Fügst du die Adresse einer Ember-Seite ein, etwa einer Neuigkeit, eines Termins oder eines Wiki-Artikels, steht dort kurz darauf ihr Titel als Link. '
                    + 'Strg+Z holt die Adresse zurück.',
                tableTitle: 'Tabellen bearbeiten',
                tableText: 'Wenn du in einer Tabelle bist, erscheint eine zweite Leiste. Damit kannst du Spalten und Zeilen hinzufügen oder entfernen und die ganze Tabelle löschen.',
                bubbleTitle: 'Schnellformatierung',
                bubbleText: 'Wenn du Text markierst, erscheint eine schwebende Leiste mit den wichtigsten Formatierungen. So kannst du schnell formatieren, ohne zur Werkzeugleiste zu scrollen.',
                rawTitle: 'Markdown-Ansicht',
                rawText: 'Mit dem Code-Button ganz rechts in der Werkzeugleiste kannst du den Roh-Markdown anzeigen und bearbeiten. So siehst du genau, was gespeichert wird.',
                tip: 'Tipp: Du kannst die meisten Formatierungen auch mit Tastenkürzel machen - z.B. Strg+B für fett, Strg+I für kursiv.',
                demoTitle: 'Beispiel: So sieht formatierter Text aus',
                blocksTitle: 'Mit dem Seiten-Editor schreiben',
                blocksText: 'Für längere Artikel kannst du einen Artikel auf den Seiten-Editor umstellen: Zeilen und Spalten, Bilder neben dem Text, Hinweiskästen, Galerien, Code-Blöcke. Dein bisheriger Text wandert in einen einzelnen Textblock und geht nicht verloren.',
                blocksKeepsText: 'Suche, PDF-Export und Versionsverlauf funktionieren weiter: gespeichert wird bei jedem Speichern der aus den Blöcken erzeugte Text. Alte Stände kannst du deshalb ansehen, aber nicht wiederherstellen, und der Weg zurück zum einfachen Textfeld ist nicht vorgesehen.',
            },
        },
        adminOverview: {
            title: 'Admin - Übersicht',
            subtitle: 'Die Startseite des Admin-Bereichs.',
            whatIs: 'Was ist der Admin-Bereich?',
            whatIsText: 'Der Admin-Bereich ist für die Verwaltung der gesamten Plattform. Die Übersicht ist seine Startseite. Oben stehen Karten mit allem, was gerade Aufmerksamkeit braucht. Darunter folgen die neuesten offenen Wachen-Anträge und Problemmeldungen.',
            whoCanSee: 'Wer hat Zugang?',
            whoCanSeeText: 'Nur Nutzer mit der Admin-Rolle können den Admin-Bereich sehen. Wenn du ihn nicht siehst, bist du kein Admin.',
            cardsTitle: 'Die Karten',
            cardsText: 'Jede Karte zählt etwas und führt mit einem Klick zu genau diesen Einträgen. Steht die Zahl auf null, ist die Karte grün, sonst gelb. Rot wird sie, wenn es dringend ist: bei fehlgeschlagenen und hängenden E-Mails und Siegel-Schlüsseln schon ab einem Eintrag, bei Problemmeldungen, unbestätigten Konten und der Warteschlange erst bei vielen.',
            allClearText: 'Der grüne Kasten „Alles erledigt" erscheint, wenn nichts Dringendes wartet. Die Warteschlange, Wachen ohne Einrichtung und unbestätigte Konten zählen dafür nicht mit, sie haben nur ihre eigenen Karten.',
            exampleTitle: 'So sehen die Karten aus',
            mailsTitle: 'Die Karten zu E-Mails',
            failedText: '„Fehlgeschlagene E-Mails" zählt alle Mails, die nicht angekommen sind und die noch niemand zur Kenntnis genommen hat. Dazu gehören die Mails der Instanz und die aller Wachen. Die Karte öffnet das Mailprotokoll direkt beim Abschnitt „Fehlgeschlagene E-Mails".',
            acknowledgeText: 'Dort nimmst du die Mails zur Kenntnis. Danach sinkt die Zahl auf der Karte und an „Monitoring" in der Seitenleiste.',
            queueText: '„Hängende E-Mails" und „E-Mails in der Warteschlange" zählen nur die Mails der Instanz selbst, nicht die der Wachen. Beide öffnen das Mailprotokoll, die hängenden direkt bei ihrer Warnung.',
            stationsTitle: 'Die Karten zu Wachen und Konten',
            stationsText: '„Wachen ohne Einrichtung" zählt die Wachen, die auf ihre Verwaltung warten: Sie kann sich noch nicht anmelden oder hat die Einrichtung noch nicht abgeschlossen. Wachen ohne eingetragene Verwaltung, Verbände und Kopien umgezogener Wachen zählen nicht mit.',
            stationsLinkText: 'Die Karte öffnet die Wachenliste mit dem Filter „Warten auf Einrichtung". Die Liste zeigt dann genau die Wachen, die die Karte zählt.',
            accountsText: '„Unbestätigte Konten" zählt Konten mit einer echten Adresse, die noch nicht bestätigt ist. Konten ohne eigene Adresse können nichts bestätigen und zählen nicht. Die Karte öffnet die Kontenliste mit genau diesem Filter.',
            otherText: 'Die übrigen Karten führen zu ihren Seiten: offene Wachen-Anträge, unerreichbare Peers, Problemmeldungen und Siegel-Schlüssel. „Föderationsanfragen offen" führt zum Abschnitt Föderation der Statistiken.',
            tip: 'Eine Karte mit einer Zahl über null ist eine Aufgabe. Klick sie an, und du landest direkt bei den Einträgen, um die es geht.',
        },
        adminStatistics: {
            title: 'Plattform-Statistiken',
            subtitle: 'Systemweite Auswertungen und Zahlen.',
            whatShown: 'Was zeigen die Statistiken?',
            whatShownText: 'Hier siehst du Zahlen über die gesamte Plattform:',
            emailSystem: 'E-Mail System - Wie viele E-Mails heute, insgesamt und in der Warteschlange sind, '
                + 'und wie viele Zustell-Sperren aktuell hinterlegt sind.',
            platform: 'Plattform - Anzahl der Wachen, Konten, Mitglieder, aktiven Sitzungen und Konten mit '
                + 'Zwei-Faktor-Anmeldung.',
            dataStore: 'Datenbestand - Termine, Anmeldungen, Anwesenheiten, Inventar-Artikel, Profilfelder.',
            charts: 'Nutzung, Personen, Wachstum, Anwesenheit und Föderation - wie die Plattform über die Zeit '
                + 'genutzt wird und wächst.',
            overviewTitle: 'Was gerade los ist',
            windowTitle: 'Zeitraum wählen',
            windowText: 'Mit dem Feld „Zeitraum“ wählst du, wie weit die Verläufe zurückreichen. Bei den letzten '
                + '30 Tagen siehst du jeden Tag einzeln. Bei 12 Monaten und beim gesamten Zeitraum siehst du einen '
                + 'Punkt pro Woche.',
            usageTitle: 'Nutzung',
            usageText: 'Hier siehst du, wie viele Personen die Plattform an einem Tag benutzt haben. Daneben stehen '
                + 'die Zahl von heute und der Durchschnitt der letzten 30 vollen Tage. Der heutige Tag zählt dort '
                + 'noch nicht mit, weil er noch nicht vorbei ist.',
            usageCounting: 'Jedes Konto zählt höchstens einmal am Tag, egal wie oft es etwas anklickt. Es wird nur '
                + 'gezählt, nicht wer es war. In der Wochenansicht siehst du den Durchschnitt der Tage dieser Woche.',
            emptyText: 'Gezählt wird erst seit dieser Version. Am Anfang sind die Verläufe deshalb kurz oder noch '
                + 'leer, und statt eines Diagramms steht dort „Noch nichts aufgezeichnet“.',
            peopleTitle: 'Personen',
            peopleText: 'Hier siehst du, wie viele Personen es auf der Plattform gibt, nach ihrem Typ. Zum Beispiel '
                + '50 Mitglieder, 10 Erziehungsberechtigte und 5 auf Probe. Archivierte Mitglieder zählen nicht mit.',
            peopleTypesText: 'Eine Person kann in zwei Wachen verschiedene Typen haben. Dann zählt sie bei beiden '
                + 'Typen. Deshalb ergeben die Typen zusammen oft mehr als „Personen insgesamt“. Die '
                + '„Mitgliedschaften“ zählen jede Wache einzeln, wer in zwei Wachen ist, zählt also zweimal.',
            growthTitle: 'Wachstum, Anwesenheit und Föderation',
            growthText: 'Unter „Wachstum“ siehst du, wie Konten, Mitgliedschaften, Wachen, Termine, '
                + 'Anwesenheitseinträge, Inventar und Verbände mehr werden. Die Plattform merkt sich das einmal am '
                + 'Tag, erst seit dieser Version. Darum steht darunter, seit wann aufgezeichnet wird.',
            attendanceText: 'Unter „Anwesenheit“ siehst du pro Monat, wie viele anwesend, abwesend oder abgesagt '
                + 'waren, und wie viele Anwesenheiten es gab. Gab es im Zeitraum keine, steht dort ein kurzer '
                + 'Hinweis statt der Diagramme.',
            federationText: 'Unter „Föderation“ siehst du, welche Wachen mit Partnern zusammenarbeiten, was sie '
                + 'teilen und ausleihen, welche anderen Instanzen bekannt sind und wie viele Wachen in Verbänden '
                + 'sind.',
            tip: 'Die Zahlen von heute ändern sich im Lauf des Tages. Am Ende des Tages bleiben sie so stehen.',
        },
        protocol: {
            title: 'Prüfungsprotokolle',
            subtitle: 'Praktische Prüfungen durchführen und dokumentieren.',
            whatIs: 'Was sind Prüfungsprotokolle?',
            whatIsText: 'Ein Prüfungsprotokoll ist eine Checkliste, mit der ein Prüfer die Fähigkeiten eines Mitglieds testet - z.B. für die Jugendflamme. Der Prüfer hakt ab, was das Mitglied kann, und am Ende werden die Punkte zusammengezählt.',
            structureTitle: 'Aufbau eines Protokolls',
            structureText: 'Ein Protokoll besteht aus Abschnitten, zum Beispiel „Notruf“ oder „Knoten“. Abschnitte können Unterabschnitte haben, so tief du willst. Darin stehen die Prüfpunkte, jeder mit seinen Punkten.',
            listTitle: 'Die Liste der Prüfungsbögen',
            listText: 'Hier siehst du alle Prüfungsbögen deiner Wache. Klicke auf einen Bogen, um ihn zu öffnen. Bögen von Partnerwachen tragen den Namen ihrer Wache. Mit dem Button „Geteilt“ blendest du sie ein oder aus.',
            shareTitle: 'Mit Partnerwachen teilen',
            shareText: 'Fahre mit der Maus über einen eigenen Bogen. Mit dem Teilen-Symbol gibst du ihn für alle Partnerwachen frei. Ein zweiter Klick nimmt die Freigabe wieder zurück.',
            shareBadgeText: 'Geteilte Bögen zeigen das Abzeichen „Mit Partnerwachen geteilt“. Die Partnerwachen können den Bogen ansehen und sich eine Kopie anlegen.',
            runsTitle: 'Prüfungsläufe',
            runsText: 'Ein Prüfungslauf ist eine konkrete Durchführung eines Protokolls. Du wählst ein Protokoll und die zu prüfenden Mitglieder aus. Jeder Lauf hat ein Datum und kann offen oder abgeschlossen sein.',
            examinersText: 'Danach legst du fest, wer welchen Abschnitt prüft. Das ist freiwillig. Ohne Planung darf jeder Prüfer alles bewerten.',
            gradingTitle: 'Prüfung durchführen',
            gradingText: 'Als Prüfer öffnest du einen Lauf und wählst ein Mitglied. Die Prüfung läuft Abschnitt für Abschnitt: du tippst auf die Checkboxen, um Punkte zu vergeben. Die großen Buttons sind für Handys optimiert.',
            lockingTitle: 'Sperrung',
            lockingText: 'Während du ein Mitglied prüfst, wird es für andere Prüfer gesperrt. So können nicht zwei Prüfer gleichzeitig am selben Mitglied arbeiten. Die Sperre wird automatisch aufgehoben, wenn du die Prüfung beendest oder verlässt.',
            exportTitle: 'PDF-Export',
            exportText: 'Nach der Prüfung kannst du das ausgefüllte Protokoll als PDF exportieren - mit allen Häkchen, Punkten pro Abschnitt, Prüfernamen und Datum.',
            tip: 'Tipp: Nutze dein Handy als Prüfer-Gerät. Die Prüfansicht ist extra für Touchscreens optimiert.',
        },
        protocolDetail: {
            title: 'Prüfungsprotokoll',
            subtitle: 'Aufbau und Inhalt eines Protokolls ansehen.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du den genauen Aufbau eines Prüfungsprotokolls: alle Abschnitte, Unterabschnitte und Prüfpunkte - mit den zugehörigen Punkten.',
            structureTitle: 'Abschnitte und Prüfpunkte',
            structureText: 'Ein Protokoll ist in Abschnitte aufgeteilt. Jeder Abschnitt hat Prüfpunkte. Rechts neben dem Namen steht, wie viele Punkte der Abschnitt mit allem darunter bringt.',
            depthText: 'Ein Abschnitt kann Unterabschnitte haben, und die wieder eigene. So baust du den Bogen genau so auf, wie die Prüfung abläuft. Tiefere Ebenen sind mit einer Linie am linken Rand eingerückt.',
            actionsTitle: 'Abschnitte bearbeiten',
            actionsText: 'Jeder Abschnitt hat rechts kleine Buttons. Mit dem Plus fügst du einen Prüfpunkt hinzu, mit dem Ordner einen Unterabschnitt. Die Schere schneidet den Abschnitt aus, der Stift bearbeitet ihn und der Mülleimer löscht ihn.',
            orderText: 'Abschnitte, Unterabschnitte und Prüfpunkte sortierst du mit den Pfeilen links neben ihnen, am Computer auch per Ziehen am Griff. Verschoben wird immer innerhalb derselben Ebene: Prüfpunkte bleiben in ihrem Abschnitt, Unterabschnitte in ihrem Abschnitt.',
            cutTitle: 'Abschnitte verschieben',
            cutText: 'Soll ein Abschnitt an eine andere Stelle, klicke bei ihm auf die Schere. Oben erscheint dann ein Hinweis mit seinem Namen. Der ausgeschnittene Abschnitt wird blasser angezeigt.',
            pasteText: 'Klicke nun bei dem Abschnitt, in den er soll, auf das Einfügen-Symbol. Er wandert mit allem, was darunter steht, ans Ende dieses Abschnitts. Mit „Auf oberster Ebene einfügen“ wird er ein Hauptabschnitt, mit „Abbrechen“ bleibt alles, wie es war.',
            bonusTitle: 'Bonuspunkte',
            bonusText: 'Im Fenster eines Prüfpunkts kannst du das Häkchen bei „Bonus“ setzen. So wird der Prüfpunkt zur Zusatzaufgabe. In der Liste steht er mit dem Abzeichen „Bonus“ und einem Plus vor den Punkten.',
            bonusCountText: 'Schafft ein Mitglied die Zusatzaufgabe, bekommt es die Punkte dazu. Zur Höchstpunktzahl zählen sie aber nicht. So helfen Bonuspunkte, die Bestehensgrenze zu erreichen.',
            thresholdTitle: 'Bestehensgrenze',
            exampleTitle: 'So sieht das Protokoll aus',
            thresholdText: 'Die Bestehensgrenze ist ein Punktwert. Ein Mitglied muss mindestens so viele Punkte erreichen, um die Prüfung zu bestehen. Bonuspunkte zählen dabei mit.',
            howTo: 'Wie nutze ich das?',
            step1: '1. Öffne ein Protokoll aus der Liste, um seinen Aufbau zu sehen.',
            step2: '2. Starte einen neuen Prüfungslauf, um Mitglieder zu prüfen.',
            tip: 'Tipp: Überprüfe den Aufbau des Protokolls, bevor du mit der Prüfung beginnst.',
        },
        protocolRunList: {
            title: 'Prüfungsläufe',
            subtitle: 'Alle Durchführungen im Überblick.',
            whatIs: 'Was sind Prüfungsläufe?',
            whatIsText: 'Ein Prüfungslauf ist eine konkrete Prüfung mit einem bestimmten Protokoll und einer Gruppe von Mitgliedern. Hier siehst du alle aktiven und abgeschlossenen Läufe.',
            statusTitle: 'Status eines Laufs',
            statusText: 'Ein Lauf ist entweder offen (Prüfungen laufen noch) oder abgeschlossen (alle Mitglieder wurden geprüft).',
            exampleTitle: 'So sieht die Liste aus',
            howTo: 'Wie erstelle ich einen Lauf?',
            step1: '1. Klicke auf „Neuer Prüfungslauf“ und wähle einen Prüfungsbogen.',
            step2: '2. Wähle die Mitglieder aus, die geprüft werden sollen, und bestätige.',
            step3: '3. Danach öffnet sich die Seite „Prüfer planen“. Dort legst du fest, wer welchen Abschnitt prüft. Du kannst den Schritt auch überspringen.',
            tip: 'Tipp: Du kannst mehrere Läufe gleichzeitig offen haben - z.B. für verschiedene Altersgruppen.',
        },
        protocolRunDetail: {
            title: 'Prüfungslauf',
            subtitle: 'Fortschritt und Ergebnisse der Mitglieder.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du alle Mitglieder dieses Prüfungslaufs und wie weit ihre Prüfung ist.',
            membersTitle: 'Mitglieder und Status',
            membersText: 'Jede Zeile zeigt ein Mitglied mit seinen Punkten. Darunter steht, wie viele Abschnitte schon fertig sind. Wird ein Mitglied gerade geprüft, siehst du ein Schloss und den Namen des Prüfers.',
            statusText: 'Rechts steht der Stand: „Abgeschlossen“ in Grün, „Gesperrt“ in Rot, während jemand prüft, oder „Ausstehend“ in Grau. Mit dem Schalter „Nur unvollständige“ blendest du fertige Mitglieder aus.',
            quizTestText: 'Kommt ein Mitglied über einen Test mit praktischem Teil auf den Durchlauf, führt der Knopf „Test" neben seinem Namen zur Bewertung dieses Tests. Du siehst ihn nur, wenn du Testergebnisse lesen darfst.',
            exampleTitle: 'So sieht die Seite aus',
            sectionsTitle: 'Abschnitte auf einen Blick',
            sectionsText: 'Unter jedem Namen steht für jeden Hauptabschnitt ein kleines Abzeichen. Grün heißt: fertig geprüft. Grau heißt: noch offen. Fährst du mit der Maus darüber, siehst du, wer den Abschnitt prüft.',
            howTo: 'Wie starte ich eine Prüfung?',
            step1: '1. Klicke bei einem Mitglied auf „Prüfen“, um die Bewertung zu starten.',
            step2: '2. Hake die Prüfpunkte ab und speichere am Ende.',
            gradeButtonText: 'Den Button „Prüfen“ siehst du nur, wenn du diese Prüfung bewerten darfst. Sind Prüfer geplant, dürfen das nur sie. Wer für einen Prüfer einspringt, trägt sich vorher auf der Planungsseite ein.',
            planTitle: 'Prüfer planen',
            planText: 'Solange die Prüfung offen ist, öffnet „Prüfer planen“ die Planung. Dort legst du fest, wer welchen Abschnitt prüft. Du kannst die Planung jederzeit ändern.',
            closeTitle: 'Prüfung abschließen',
            closeText: 'Mit „Prüfung abschließen“ beendest du den ganzen Lauf. Danach kann niemand mehr bewerten. Die Ergebnisse findest du in der „Auswertung“.',
            tip: 'Tipp: Du kannst die Prüfung jederzeit unterbrechen und später weitermachen.',
        },
        protocolEvaluation: {
            title: 'Prüfungsauswertung',
            subtitle: 'Ergebnisse aller Mitglieder vergleichen.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Die Auswertung zeigt eine Vergleichstabelle aller Mitglieder eines Prüfungslaufs. Du siehst die Punkte pro Abschnitt und pro Mitglied auf einen Blick.',
            summaryTitle: 'Vergleichstabelle',
            summaryText: 'Die Tabelle zeigt die Abschnitte als Zeilen und die Mitglieder als Spalten. Jede Zelle zeigt die erreichten Punkte, farbig markiert nach Leistung.',
            exportTitle: 'PDF und ZIP Export',
            exportText: 'Du kannst die gesamte Tabelle als PDF exportieren oder alle Einzelergebnisse als ZIP herunterladen. Fuer jedes Mitglied gibt es auch einen eigenen PDF-Button in der Tabelle.',
            tableTitle: 'So sieht die Tabelle aus',
            tableText: 'Jede Spalte steht für ein Mitglied. In der Kopfzeile findest du den PDF-Button für das Einzelergebnis.',
            colorsTitle: 'Farbliche Bewertung',
            colorsText: 'Die Zellen sind farbig markiert: Gruen bedeutet sehr gut (ab 90%), Gelb ist gut (ab 60%), Orange ist ausreichend (ab 30%), und Rot bedeutet, dass weniger als 30% erreicht wurden.',
            tip: 'Tipp: Nutze den PDF-Export der Tabelle als Gesamtüberblick und die Einzel-PDFs als Nachweis für die Mitglieder.',
        },
        protocolGrading: {
            title: 'Mitglied prüfen',
            subtitle: 'Prüfpunkte abhaken und Punkte vergeben.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Auf dieser Seite führst du die Prüfung eines einzelnen Mitglieds durch. Du gehst die Prüfpunkte Abschnitt für Abschnitt durch und hakst ab, was das Mitglied kann.',
            howTo: 'Wie prüfe ich ein Mitglied?',
            step1: '1. Tippe auf einen Prüfpunkt, um ihn als bestanden zu markieren (grün) oder abzuwählen.',
            step2: '2. Arbeite alle Abschnitte durch. Die Punkte werden automatisch zusammengezählt.',
            step3: '3. Markiere jeden Abschnitt mit „Geprüft & Weiter“ oder „Geprüft & Beenden“. Ist der letzte markiert, ist die Prüfung des Mitglieds abgeschlossen.',
            exampleTitle: 'So sieht die Bewertung aus',
            sectionsTitle: 'Abschnitte wechseln',
            sectionsText: 'Oben stehen die Hauptabschnitte als Buttons, jeweils mit den erreichten Punkten. Erledigte zeigen einen grünen Haken. Darunter siehst du die Gesamtpunktzahl. Oben rechts speicherst und verlässt du die Bewertung.',
            openSectionsText: 'Der Hinweis „Noch nicht abgeschlossen“ nennt deine Abschnitte, die noch nicht als geprüft markiert sind. So vergisst du keinen.',
            checkTitle: 'Prüfpunkte abhaken',
            checkText: 'Tippe auf einen Prüfpunkt, um ihn als bestanden zu markieren. Unterabschnitte stehen mit ihrem Namen darunter, so tief der Bogen geht. Mit dem Haken oben rechts markierst du den Abschnitt als geprüft.',
            bonusText: 'Prüfpunkte mit dem Abzeichen „Bonus“ sind Zusatzaufgaben. Ihre Punkte zählen zur Punktzahl, aber nicht zur Höchstpunktzahl.',
            plannedTitle: 'Geplante Prüfer',
            plannedText: 'Wurden für die Prüfung Prüfer geplant, siehst du nur deine eigenen Abschnitte. Dazu kommen die Abschnitte, für die niemand eingeteilt ist. Alle anderen bewerten die übrigen Prüfer.',
            navigationTitle: 'Navigation',
            navigationText: 'Unten findest du die Buttons zum Weitergehen. „Geprüft & Weiter“ markiert den Abschnitt und springt zum nächsten. „Geprüft & Beenden“ markiert ihn und verlässt die Bewertung. Hat das Mitglied danach noch offene Abschnitte, zeigt Ember die nächste Station in der Reihenfolge des Bogens und wer sie bewertet. Nach dem letzten Abschnitt geht es beim ersten offenen weiter.',
            finishText: 'Sobald jeder Abschnitt als geprüft markiert ist, auch die Abschnitte der anderen Prüfer, ist die Prüfung des Mitglieds abgeschlossen und das Ergebnis gespeichert. Wer den letzten Abschnitt markiert, kommt danach zurück zur Prüfung.',
            lockTitle: 'Sperrung', lockText: 'Während du prüfst, ist das Mitglied für andere Prüfer gesperrt.',
            tip: 'Tipp: Nutze ein Handy oder Tablet - die Prüfansicht ist extra für Touchscreens optimiert.',
        },
        protocolRunPlan: {
            title: 'Prüfer planen',
            subtitle: 'Festlegen, wer welchen Abschnitt prüft.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier legst du fest, wer bei einer Prüfung welchen Abschnitt bewertet. Für jeden Abschnitt wählst du einen oder mehrere Prüfer aus. Zur Auswahl stehen alle Mitglieder, die Protokolle bewerten dürfen.',
            whenText: 'Die Seite öffnet sich, nachdem du einen neuen Prüfungslauf angelegt hast. Später erreichst du sie über „Prüfer planen“ auf der Seite der Prüfung.',
            howTo: 'Wie plane ich die Prüfer?',
            step1: '1. Klicke bei einem Abschnitt in das Feld „Prüfer auswählen“ und wähle die Prüfer aus.',
            step2: '2. Mach das bei allen Abschnitten, die eigene Prüfer brauchen.',
            step3: '3. Klicke auf „Speichern“. Danach öffnet sich die Prüfung.',
            exampleTitle: 'So sieht die Planung aus',
            inheritTitle: 'Prüfer von oben',
            inheritText: 'Wer einen Abschnitt prüft, prüft auch alle Unterabschnitte darin. Bei einem Unterabschnitt steht dann „Geprüft von:“ mit diesen Namen. Du kannst dort trotzdem weitere Prüfer dazunehmen.',
            copyTitle: 'Wie beim letzten Mal',
            copyText: 'Prüfst du oft mit denselben Leuten? Dann klicke auf „Wie beim letzten Mal“. So übernimmst du die Planung der letzten geplanten Prüfung mit diesem Bogen. Gibt es noch keine, weist dich ein Hinweis darauf hin.',
            unassignedTitle: 'Abschnitte ohne Prüfer',
            unassignedText: 'Ein Hinweis oben nennt alle Abschnitte, für die noch niemand eingeteilt ist. Das ist erlaubt. Diese Abschnitte darf jeder Prüfer dieser Prüfung bewerten.',
            whoGradesTitle: 'Wer darf bewerten?',
            whoGradesText: 'Sobald Prüfer geplant sind, bewerten nur noch sie diese Prüfung. Jeder sieht dabei nur seine eigenen Abschnitte und die ohne Prüfer. Das gilt auch für die Verwalter der Protokolle: Wer einspringt, trägt sich auf der Planungsseite ein.',
            skipText: 'Brauchst du keine Planung, klicke auf „Ohne Prüfer weiter“. Dann darf wie bisher jeder Prüfer alle Abschnitte bewerten.',
            tip: 'Tipp: Plane die Prüfer schon vor dem Prüfungstag. Dann weiß jeder, welche Aufgaben er abnimmt.',
        },
        quizCatalogGenerate: {
            title: 'Fragen generieren',
            subtitle: 'Neue Fragen automatisch mit KI erstellen.',
            whatIs: 'Was ist die KI-Generierung?',
            whatIsText: 'Auf dieser Seite kannst du automatisch Fragen für einen Katalog erstellen lassen. Du gibst an, welche Fragetypen und wie viele Fragen du möchtest - die KI erstellt passende Vorschläge.',
            howTo: 'Wie funktioniert es?',
            step1: '1. Wähle Fragetypen und Anzahl aus.',
            step2: '2. Klicke auf „Generieren" - die KI erstellt Vorschläge.',
            step3: '3. Prüfe die Vorschläge. Nicht gefällt? Klicke auf den Pfeil-Button, um eine Frage neu zu generieren.',
            step4: '4. Klicke auf „Ausgewählte übernehmen", um die guten Fragen in den Katalog zu übernehmen.',
            previewLabel: 'Vorschau generierter Fragen',
            apiKeyTitle: 'API-Schlüssel',
            apiKeyText: 'Du brauchst einen API-Schlüssel eines KI-Anbieters (z.B. OpenAI). Du trägst ihn einmal in den KI-Einstellungen ein, dann bleibt er verschlüsselt in deinem Konto gespeichert. Auf Wunsch hinterlegst du ihn auch für die ganze Wache.',
            acceptButton: 'Ausgewählte übernehmen',
            tip: 'Tipp: Gib im Prompt möglichst genaue Themen an - dann werden die Fragen besser.',
        },
        quizCatalogMcFill: {
            title: 'Falsche Antworten ergänzen',
            subtitle: 'Zusätzliche Antwortmöglichkeiten für Auswahlfragen erzeugen lassen.',
            whatIs: 'Was ist das?',
            whatIsText: 'Eine Auswahlfrage braucht neben der richtigen Antwort auch falsche zur Auswahl. Diese Seite lässt sich für alle Auswahlfragen eines Katalogs auf einmal passende falsche Antworten vorschlagen.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Stelle oben ein, ob eine feste Anzahl dazukommen soll oder auf wie viele Antworten aufgefüllt wird.',
            howToStep2: 'Klicke auf „Generieren". Ein Zähler zeigt, welche Frage gerade dran ist.',
            howToStep3: 'Prüfe die Vorschläge, ändere oder lösche einzelne und speichere dann alles.',
            exampleTitle: 'So sieht die Einstellung aus',
            exampleText: 'Ein Umschalter für die Zählweise, ein Zahlenfeld und die Schaltfläche zum Starten.',
            reviewTitle: 'Die Prüfung',
            reviewText: 'Pro Frage siehst du zuerst die richtigen Antworten grün, dann die schon vorhandenen falschen grau und ganz unten die neuen Vorschläge mit einem Stern. Nur die Vorschläge lassen sich ändern oder entfernen.',
            reviewExampleTitle: 'So sieht die Prüfung aus',
            saveTitle: 'Speichern',
            saveText: 'Speichern hängt alle verbleibenden Vorschläge als falsche Antworten an. Danach landest du wieder im Katalog. Ohne Vorschläge bleibt die Schaltfläche grau.',
            keyTitle: 'Du brauchst einen Zugang',
            keyText: 'Wie überall bei der automatischen Erstellung brauchst du einen Zugangsschlüssel für einen Anbieter. Fehlt er, erscheint oben ein roter Hinweis.',
            tip: 'Lies die Vorschläge wirklich durch. Eine falsche Antwort, die zufällig auch stimmt, macht die Frage unbrauchbar.',
        },
        quizCatalogCreateImport: {
            title: 'Katalog aus Datei anlegen',
            subtitle: 'Einen neuen Fragenkatalog aus einer Datei aufbauen.',
            whatIs: 'Wofür ist diese Seite?',
            whatIsText: 'Hier entsteht ein neuer Katalog aus einer Datei: entweder aus einer Katalogdatei, die jemand anders exportiert hat, oder aus einer Tabelle mit deinen eigenen Fragen.',
            formatTitle: 'Welche Dateien gehen?',
            formatJson: 'Eine Katalogdatei bringt Name, Beschreibung, Kategorien und Fragen schon mit. Name und Beschreibung kannst du vor dem Anlegen noch ändern. '
                + 'Der Export eines Katalogs ist ein ZIP-Archiv, das auch die Bilder der Fragen enthält. Der Import nimmt dieses Archiv ebenso wie eine einfache JSON-Datei, aus dem Archiv kommen die Bilder mit.',
            formatCsv: 'Eine Tabelle (.csv) enthält nur Fragen. Du gibst dem Katalog dann selbst einen Namen und ordnest im nächsten Schritt die Spalten zu.',
            referenceTitle: 'Aufbau der Dateien',
            referenceText: 'Jedes Feld beider Formate, mit dem was es bedeutet und ob es Pflicht ist. Im Import selbst steht dieselbe Übersicht, dort mit einer Beispieldatei zum Herunterladen.',
            previewTitle: 'Vorschau vor dem Anlegen',
            previewText: 'Vor dem Anlegen siehst du jede Frage einzeln und kannst sie ändern oder überspringen. Erst mit dem Klick auf Importieren wird etwas angelegt.',
            rejectedTitle: 'Wenn die Datei nicht passt',
            rejectedText: 'Passt etwas in der Datei nicht, wird nichts angelegt und du bekommst jede fehlerhafte Stelle einzeln genannt. So kannst du alle auf einmal korrigieren.',
            tip: 'Tipp: Willst du Fragen zu einem Katalog hinzufügen, der schon existiert, nutze den Import auf der Seite dieses Katalogs.',
        },
        quizCatalogImport: {
            title: 'Fragen importieren',
            subtitle: 'Fragen aus einer Datei in diesen Katalog laden.',
            whatIs: 'Was ist der Import?',
            whatIsText: 'Mit dem Import kannst du viele Fragen auf einmal aus einer Tabellendatei oder einer Katalogdatei in diesen Katalog laden. Die Tabelle kannst du z.B. in Excel oder Google Sheets erstellen.',
            stepsTitle: 'So läuft der Import ab',
            step1Title: 'Datei auswählen',
            step1Text: 'Eine Tabelle (.csv) oder eine Katalogdatei, also eine JSON-Datei oder ein ZIP-Archiv mit Bildern. Bei einer Tabelle stellst du hier auch das Spaltentrennzeichen ein, falls sie Semikolons statt Kommas verwendet.',
            step2Title: 'Spalten zuordnen',
            step2Text: 'Nur bei einer Tabelle: du legst fest, welche Spalte was bedeutet. Zugeordnet sein muss allein die Spalte mit den Fragen, alles andere ist freiwillig.',
            step3Title: 'Vorschau und Import',
            step3Text: 'Jede Frage steht einzeln da und lässt sich ändern oder überspringen. Erst mit dem Klick auf Importieren wird etwas angelegt.',
            formatTitle: 'Format der Datei',
            formatText: 'Beide Formate sind unten vollständig beschrieben. Im Import selbst findest du dieselbe Übersicht und kannst dort ein Beispiel herunterladen, das sich unverändert importieren lässt.',
            rejectedTitle: 'Wenn etwas nicht passt',
            rejectedText: 'Stimmt etwas in der Datei nicht, wird nichts angelegt und jede fehlerhafte Stelle einzeln genannt, mit der Nummer der Frage. So kannst du alle auf einmal korrigieren, statt nach jedem Versuch nur den nächsten Fehler zu sehen.',
            tip: 'Tipp: Speichere die Datei mit UTF-8-Kodierung, damit Umlaute richtig dargestellt werden.',
        },
        quizTestEdit: {
            title: 'Test bearbeiten',
            subtitle: 'Abschnitte, Quellen, Zeitlimit und Einstellungen anpassen.',
            whatIs: 'Was kann ich hier tun?',
            whatIsText: 'Auf dieser Seite bearbeitest du die Konfiguration eines Tests: Name, Abschnitte mit Frageanzahl, Zeitlimit und weitere Einstellungen.',
            basicTitle: 'Grundeinstellungen',
            basicText: 'Gib einen Namen für den Test ein. Du kannst festlegen, ob die Fragen zufällig gemischt werden, und ein Zeitlimit setzen.',
            nameLabel: 'Testname',
            shuffleLabel: 'Fragen mischen',
            timeLimitLabel: 'Zeitlimit aktivieren',
            sectionsTitle: 'Abschnitte',
            sectionsText: 'Jeder Abschnitt zieht eine bestimmte Anzahl Fragen aus einem Katalog. Füge Abschnitte hinzu, um verschiedene Themen zu kombinieren.',
            restrictionsTitle: 'Einschränkungen',
            restrictionsText: 'Du kannst festlegen, ob der Test nur für bestimmte Gruppen zugänglich ist oder ob ein Mitglied den Test mehrfach machen darf.',
            tip: 'Tipp: Teste den Test selbst, bevor du ihn aktivierst - so findest du Fehler rechtzeitig.',
        },
        quizTestEvaluate: {
            title: 'Test auswerten',
            subtitle: 'Antworten eines Mitglieds durchgehen und bewerten.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Hier siehst du alle Antworten eines Mitglieds für einen Test. Automatisch auswertbare Fragen sind bereits bewertet. Freitext-Antworten musst du selbst mit Punkten versehen.',
            autoTitle: 'Automatische Auswertung',
            autoText: 'Multiple Choice, Wahr/Falsch, Zuordnung, Reihenfolge, Lückentext und die Bildfragen werden automatisch bewertet. Du siehst sofort, ob die Antwort richtig war.',
            picturesText: 'Bei „Bild beschriften" ist jeder Begriff mit Haken oder Kreuz markiert. Daneben steht, wo er gesetzt wurde und, wenn das falsch war, wo er hingehört. Verwendete falsche Begriffe sind rot markiert. Bei „Bilder zuordnen" zeigt jedes Bild den gewählten Begriff, bei einem falschen steht der richtige darunter.',
            manualLabel: 'Manuell bewerten',
            manualTitle: 'Manuelle Bewertung',
            manualText: 'Freitext- und Bild/Text-Antworten musst du selbst bewerten. Trage die erreichten Punkte ein und klicke auf „Speichern".',
            practicalTitle: 'Theorie und Praxis',
            practicalText: 'Hat der Test einen praktischen Teil, siehst du oben die Punkte aus Theorie und Praxis und die Summe. Solange das Ergebnis aus dem Durchlauf fehlt, ist die Praxis offen. Danach zeigt ein Zeichen, ob der Test bestanden ist.',
            practicalOfferText: 'Hat die Person schon ein Ergebnis im Durchlauf, das noch zu keinem Versuch zählt, erscheint ein Hinweis. Mit „Übernehmen" zählt es zu diesem Versuch.',
            howTo: 'Wie werte ich aus?',
            step1: '1. Scrolle durch alle Antworten und prüfe die Freitext-Antworten.',
            step2: '2. Trage Punkte ein und klicke auf „Bewertung speichern".',
            tip: 'Tipp: Du kannst die Bewertung jederzeit ändern, solange der Test noch nicht geschlossen ist.',
        },
        quizPaperSheets: {
            title: 'Papierbögen',
            subtitle: 'Tests auf Papier drucken und die Bögen im Blick behalten.',
            whatIs: 'Wofür sind Papierbögen?',
            whatIsText: 'Nicht jeder schreibt einen Test gern am Bildschirm. Darum lässt sich ein laufender Test auf Papier drucken. Die Antworten trägst du später ein, und daraus wird ein bewerteter Versuch.',
            printTitle: 'Bögen drucken',
            printText: 'Öffne den Test und wähle im Menü „Aktionen" den Punkt „Bögen drucken". Du kannst eine Anzahl leerer Bögen drucken oder für jede gewählte Person einen Bogen mit ihrem Namen. Auf jedem Bogen sind die Antworten anders gemischt.',
            codeText: 'Jeder Bogen hat einen eigenen Code und einen QR-Code. Darüber findest du später genau diesen Bogen wieder.',
            practicalText: 'Hat der Test einen praktischen Teil, steht unter dem Titel jedes Bogens der Prüfungsdurchlauf mit Datum und darunter jede Station mit den Prüfern, bei denen sich die Person meldet.',
            listTitle: 'Die Liste der Bögen',
            listText: 'Unter „Ergebnisse" siehst du alle gedruckten Bögen mit Code, Person und Druckdatum. „Offen" heißt, der Bogen wartet noch auf seine Antworten. „Eingetragen" heißt, die Antworten sind schon übernommen. Über den Stift trägst du einen offenen Bogen ein, über den Stern öffnest du die Bewertung.',
            voidText: 'Ist ein Bogen verloren gegangen oder unbrauchbar, kannst du ihn mit dem Verbotszeichen ungültig machen. Davor erscheint eine Rückfrage. Ein ungültiger Bogen nimmt keine Antworten mehr an.',
            enterTitle: 'Bögen eintragen',
            enterText: 'Wie du die Antworten eines Bogens überträgst, steht in einem eigenen Artikel.',
            enterLink: 'Zum Artikel „Bogen eintragen"',
            badgeTitle: 'Versuche von Papier',
            badgeText: 'Versuche, deren Antworten von einem Bogen stammen, tragen in der Liste der Versuche und in der Bewertung dieses Zeichen.',
            tip: 'Tipp: Drucke lieber ein paar leere Bögen mehr. Was übrig bleibt, machst du danach einfach ungültig.',
        },
        quizPaperEntry: {
            title: 'Bogen eintragen',
            subtitle: 'Antworten von einem Papierbogen übernehmen.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Ein Test lässt sich auf Papier drucken. Wenn jemand einen Bogen ausgefüllt hat, trägst du hier ein, was darauf steht. Daraus wird ein bewerteter Versuch, wie beim Test am Bildschirm.',
            openText: 'Jeder Bogen hat einen Code und einen QR-Code. Scanne den QR-Code mit dem Handy oder tippe den Code im Test unter „Ergebnisse" ein.',
            howTo: 'Wie trage ich einen Bogen ein?',
            step1: '1. Steht auf dem Bogen kein Name, wähle zuerst die Person, die ihn ausgefüllt hat. Wer schon einen Versuch in diesem Test hat, steht nicht zur Auswahl.',
            step2: '2. Gehe die Fragen der Reihe nach durch. Sie stehen in derselben Reihenfolge und Mischung wie auf dem Papier.',
            step3: '3. Klicke unten auf „Bogen eintragen". Danach öffnet sich die Bewertung des neuen Versuchs. Hat der Test einen praktischen Teil, kommt die Person dabei auch auf den Prüfungsdurchlauf.',
            exampleTitle: 'So sieht das aus',
            kindsTitle: 'Was trage ich wo ein?',
            kindsText: 'Bei Multiple Choice setzt du Haken bei den angekreuzten Antworten. Bei Reihenfolge, Zuordnung und Lücken mit Wortliste wählst du die Zahl oder den Eintrag, der auf dem Bogen steht. Freitext tippst du ab. Eine leere Frage zählt als nicht beantwortet.',
            picturesText: 'Bei Bildern mit Nummern wählst du die Nummer, die neben dem Begriff steht. Bei eingekreisten Stellen wählst du einen Begriff und klickst im Bild auf die eingekreiste Stelle. Bei „Bilder zuordnen" wählst du unter jedem Bild die Nummer des Begriffs.',
            enteredTitle: 'Schon eingetragen',
            enteredText: 'Ein Bogen lässt sich nur einmal eintragen. Öffnest du ihn danach wieder, kommst du von hier direkt zur Bewertung. Ein ungültig gemachter Bogen nimmt keine Antworten mehr an.',
            tip: 'Tipp: Fehler beim Eintragen kannst du danach in der Bewertung korrigieren. Dort lassen sich die Punkte jeder Antwort ändern.',
            sampleTest: 'Grundlagen Brandbekämpfung',
            sampleChoiceTitle: 'Welches Löschmittel eignet sich für brennendes Fett?',
            sampleOptionA: 'Löschdecke',
            sampleOptionB: 'Wasser',
            sampleOptionC: 'Schaum aus dem Feuerlöscher für Brandklasse A',
            sampleOrderingTitle: 'Bringe die Schritte in die richtige Reihenfolge.',
            sampleStep1: 'Notruf absetzen',
            sampleStep2: 'Eigene Sicherheit prüfen',
            sampleStep3: 'Erste Hilfe leisten',
        },
        quizTestTake: {
            title: 'Test schreiben',
            subtitle: 'Fragen beantworten und Test abgeben.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Auf dieser Seite beantwortest du die Fragen eines Tests. Du siehst eine Frage nach der anderen und kannst am Ende alles abgeben.',
            howTo: 'Wie schreibe ich einen Test?',
            step1: '1. Lies jede Frage sorgfältig durch.',
            step2: '2. Wähle deine Antwort aus oder tippe sie ein.',
            step3: '3. Nutze die Pfeile unten, um zwischen Fragen zu wechseln. Du kannst jederzeit zurückgehen.',
            progressTitle: 'Timer und Fortschritt',
            progressText: 'Oben siehst du, bei welcher Frage du gerade bist, und wenn ein Zeitlimit gesetzt ist, die verbleibende Zeit. Die Punkte darunter zeigen alle Fragen - beantwortete Fragen werden farbig markiert.',
            questionCounter: 'Frage {current} von {total}',
            questionTitle: 'Fragen beantworten',
            questionText: 'Jede Frage wird einzeln angezeigt. Es gibt verschiedene Fragetypen - bei Multiple Choice tippst du auf die richtige Antwort.',
            exampleQuestion: 'Welche Notrufnummer wählst du bei einem Feuer?',
            typesTitle: 'Fragetypen',
            typesText: 'Es gibt verschiedene Arten von Fragen:',
            typesList: 'Multiple Choice, Wahr/Falsch, Lückentext, Reihenfolge, Zuordnung, Bild und Text, Bild beschriften, Bilder zuordnen, Freitext.',
            picturesText: 'Bei „Bild beschriften" und „Bilder zuordnen" tippst du zuerst einen Begriff an und dann die passende Nummer, Stelle oder das passende Bild. Mit der Maus lassen sich Begriffe auch hinziehen. Per Tastatur sind Begriffe, Marker und Bilder Schaltflächen, und ein Begriff in einer Zone lässt sich mit den Pfeiltasten verschieben. Ein Klick auf einen gesetzten Begriff legt ihn zurück in die Liste.',
            navigationTitle: 'Navigation',
            navigationText: 'Unten findest du Buttons zum Vor- und Zurückblättern. In der Mitte kannst du den Test abgeben.',
            submitTitle: 'Test abgeben',
            submitText: 'Wenn du auf „Test abgeben" klickst, erscheint ein Bestätigungsfenster. Danach kannst du keine Antworten mehr ändern.',
            tip: 'Tipp: Prüfe alle Antworten nochmal, bevor du abgibst - danach ist keine Änderung mehr möglich.',
            practicalTitle: 'Praktischer Teil',
            practicalText: 'Manche Tests haben einen praktischen Teil. Nach dem Abgeben siehst du dann, wann der Durchlauf ist und bei wem du dich an jeder Station meldest. Daneben steht, ob dein praktischer Teil schon erledigt ist.',
            practicalListText: 'Auch in der Liste der Tests steht bei abgegebenen Tests, ob die Praxis noch offen oder erledigt ist.',
        },
        quizTestCreate: {
            title: 'Test erstellen',
            subtitle: 'Einen neuen Test anlegen.',
            whatIs: 'Was ist ein Test?',
            whatIsText: 'Ein Test besteht aus Abschnitten, die Fragen aus verschiedenen Katalogen ziehen. Du kannst Zeitlimits, Zufallsmischung und Zugangsbeschränkungen einstellen.',
            howTo: 'Wie erstelle ich einen Test?',
            step1: '1. Gib einen Namen und eine Beschreibung ein.',
            step2: '2. Stelle optional ein Zeitlimit, Start- und Enddatum und Mischung ein.',
            step3: '3. Füge Abschnitte hinzu und wähle Kataloge und Frageanzahl.',
            basicTitle: 'Grundeinstellungen',
            basicText: 'Oben gibst du den Namen und die Beschreibung ein. Du kannst ein Start- und Enddatum setzen, die Fragen mischen lassen und ein Zeitlimit aktivieren.',
            restrictionsTitle: 'Zugangsbeschränkungen',
            restrictionsText: 'Du kannst festlegen, welche Mitglieder den Test sehen und schreiben dürfen. Nutze dafür die Einschränkungen nach Gruppen oder Typen.',
            restrictionsHint: 'Hier kannst du den Zugang auf bestimmte Gruppen oder Mitgliedstypen beschränken.',
            sectionsTitle: 'Abschnitte und Quellen',
            sectionsText: 'Jeder Test besteht aus Abschnitten. Jeder Abschnitt zieht Fragen aus einem Katalog. Du wählst den Katalog, optional eine Kategorie und die Anzahl der Fragen.',
            nextTitle: 'Speichern',
            nextText: 'Wenn du alles eingestellt hast, klicke auf Speichern. Du wirst dann zur Detailseite des Tests weitergeleitet.',
            tip: 'Tipp: Du kannst den Test jederzeit bearbeiten, bevor du ihn aktivierst.',
        },
        adminSettings: {
            title: 'Plattform-Einstellungen',
            subtitle: 'Globale Konfiguration der Plattform.',
            registrationTitle: 'Wachenregistrierung',
            registrationText: 'Hier kannst du festlegen, ob neue Wachen sich selbst registrieren können. Wenn deaktiviert, können nur Admins neue Wachen anlegen.',
            pushTitle: 'Push-Benachrichtigungen',
            pushText: 'Hier schaltest du Push-Benachrichtigungen für die ganze Instanz an oder aus. Ausgeschaltet geht kein Push mehr raus, und was gerade auf den Versand wartete, verfällt; die angemeldeten Geräte bleiben bestehen und bekommen wieder Pushes, sobald du es einschaltest. Zugestellt wird über die Push-Dienste der Browserhersteller, eine eigene Einrichtung braucht es nicht.',
            messagesTitle: 'Nachrichten',
            messagesText: 'Hier schaltest du Nachrichten für die ganze Instanz an oder aus. Ausgeschaltet '
                + 'verschwinden private Unterhaltungen und Wachenchats für alle, der Knopf im Kopf der '
                + 'Seite und im Kurzprofil fällt weg, und die tägliche Mail bleibt aus. Gelöscht wird '
                + 'nichts: Schaltest du sie wieder an, ist alles wie vorher da.',
            mailLocaleTitle: 'Sprache für System-E-Mails',
            mailLocaleText: 'System-E-Mails werden in der Sprache der Wache geschrieben, aus der '
                + 'das Konto angelegt wurde. Für Konten ohne Wache - Selbstregistrierung und das '
                + 'beim ersten Start angelegte Administratorkonto - gilt die hier eingestellte '
                + 'Sprache. Sie greift sofort und rückwirkend, weil die Sprache bei jedem Versand '
                + 'neu bestimmt wird. Zur Auswahl steht, wofür diese Instanz Vorlagen mitbringt; '
                + 'die Sprache einer Wache änderst du in deren Verwaltung.',
            inventoryIdsTitle: 'Kennungen von Gegenständen',
            inventoryIdsText: 'Innerhalb eines Inventars sind Kennungen eindeutig, solange das Inventar es nicht '
                + 'abschaltet. Hier legst du zusätzlich fest, dass keine Kennung auf der ganzen Instanz zweimal '
                + 'vorkommt, über alle Wachen hinweg. Vor dem Einschalten zeigt die Seite, wie viele Kennungen schon '
                + 'mehr als einen Gegenstand tragen; sie bleiben bestehen und sind in den Listen markiert. Trifft '
                + 'eine Kennung auf einen Gegenstand einer anderen Wache, stehen in der Ablehnung weder der Gegenstand '
                + 'noch die Wache.',
            themeTitle: 'Erscheinungsbild',
            themeText: 'Hier legst du das Standard-Farbschema und den Standard-Stil fest. Diese gelten für alle Nutzer, die kein eigenes Farbschema gewählt haben. Du kannst auch den Stil sperren und die Pride-Flagge ganzjährig anzeigen lassen.',
            exampleTitle: 'So sieht die Seite aus',
            tip: 'Wach- und Benutzereinstellungen können das Standard-Farbschema überschreiben - nur der gesperrte Stil gilt für alle.',
        },
        clusterOverview: {
            title: 'Verband',
            subtitle: 'Was ein Verband ist und wofür du ihn nutzt.',
            whatTitle: 'Was ist ein Verband?',
            whatText: 'Ein Verband fasst mehrere Wachen unter einem gemeinsamen Dach zusammen, zum Beispiel einen Kreisverband mit seinen Ortsgruppen. Er hat eigene Mitglieder, eigene Rechte und eigene Seiten, unabhängig von den Wachen, die zu ihm gehören.',
            membershipTitle: 'Verband und Wache sind getrennt',
            membershipText: 'Deine Rechte im Verband haben nichts mit deinen Rechten in einer Wache zu tun. Wer den Verband verwaltet, ist damit noch lange nicht in jeder Wache angemeldet, und umgekehrt.',
            switchTitle: 'Zwischen Verbänden wechseln',
            switchText: 'Gehörst du zu mehreren Verbänden, wählst du unten in der Seitenleiste aus, für welchen du gerade arbeitest. Die Seite lädt danach neu, damit alles zum gewählten Verband passt. Jeder Tab im Browser bleibt bei seinem Verband, ein Wechsel in einem Tab ändert die anderen nicht.',
            tip: 'Über die Schaltfläche unten in der Seitenleiste kommst du jederzeit zurück in deine Wache.',
        },
        clusterSettings: {
            title: 'Verbands-Einstellungen',
            subtitle: 'Name und Beschreibung des Verbands pflegen.',
            nameTitle: 'Name',
            nameText: 'Der Name des Verbands erscheint in der Seitenleiste und überall dort, wo der Verband auftritt. Ändern kannst du ihn jederzeit, die Zuordnung der Wachen bleibt davon unberührt.',
            descriptionTitle: 'Beschreibung',
            descriptionText: 'Ein kurzer Text, der erklärt, wofür der Verband steht. Er ist optional und darf leer bleiben.',
            whoTitle: 'Wer darf das ändern?',
            whoText: 'Die Einstellungen sieht nur, wer im Verband das Recht für allgemeine Einstellungen hat. Ohne dieses Recht taucht der Punkt in der Seitenleiste gar nicht erst auf.',
            tip: 'Der Name wird sofort übernommen, ein erneutes Anmelden ist nicht nötig.',
        },
        clusterDocumentTemplates: {
            title: 'Dokumentvorlagen des Verbands',
            subtitle: 'Briefe und PDFs, die alle Wachen des Verbands für ihre Mitglieder verwenden',
            whatIs: 'Wofür Vorlagen des Verbands da sind',
            whatIsText: 'Eine Vorlage des Verbands wird einmal geschrieben und von allen seinen Wachen verwendet, '
                + 'zum Beispiel eine Bescheinigung im Briefkopf des Verbands oder ein Formular wie eine '
                + 'Einverständniserklärung. Der Editor ist derselbe wie bei einer Wache.',
            stationsText: 'Die Wachen sehen die Vorlage in ihrer Liste mit dem Zeichen „Vom Verband" und erstellen '
                + 'daraus Dokumente für ihre Mitglieder. Ändern kann sie nur der Verband. Jedes Dokument wird bei der '
                + 'Wache des Mitglieds abgelegt.',
            placeholdersTitle: 'Platzhalter',
            placeholdersText: 'Platzhalter füllt Ember mit den Daten des Mitglieds und seiner eigenen Wache: Name, '
                + 'Anschrift und Logo der Wache sind für jedes Mitglied die richtigen. Dazu kommen Name und Anschrift '
                + 'des Verbands und die Profilfelder des Verbands. Erreicht ein Profilfeld eine Wache nicht, fehlt der '
                + 'Wert dort.',
            previewText: 'Der Verband hat keine eigenen Mitglieder. Die Vorschau zeigt deshalb die Platzhalter mit '
                + 'ihrem Namen.',
            selfServiceTitle: 'Selbst erstellen',
            selfServiceText: 'Der Verband bietet eine Vorlage zum Selbst-Erstellen an und legt die Wartezeit fest. Ob '
                + 'und für wen Mitglieder sie selbst erstellen, entscheidet jede Wache für sich.',
            filesTitle: 'Bilder und Schriften',
            picturesText: 'Bilder für Briefkopf und Text kommen aus den Medien des Verbands. Was dort von einer '
                + 'Vorlage verwendet wird, bleibt erhalten.',
            fontsText: 'Vorlagen des Verbands verwenden die Schriften des Verbands und der Instanz, aber keine '
                + 'Schrift einer einzelnen Wache.',
            listTitle: 'Liste und Kopien',
            listText: 'Die Liste beginnt mit den Vorlagen, aus denen zuletzt an einer der Wachen ein Dokument '
                + 'erstellt wurde. Über die Spalten sortierst du stattdessen nach Name, „Erstellt", „Geändert" oder '
                + '„Zuletzt verwendet".',
            duplicateText: '„Duplizieren" legt eine Kopie einer Vorlage des Verbands an, mit allem, was gespeichert '
                + 'ist, und öffnet sie im Editor. Auch jede Wache kann eine Vorlage des Verbands duplizieren und '
                + 'erhält damit eine eigene, die sie frei ändert.',
            rightsTitle: 'Wer was darf',
            rightsText: 'Vorlagen, Schriften und Medien des Verbands bearbeitet, wer im Verband „Dokumentvorlagen" '
                + 'hat.',
            tip: 'Lege Bescheinigungen, die alle Wachen gleich brauchen, im Verband an. Eine Änderung gilt dann für '
                + 'alle Wachen auf einmal.',
        },
        clusterMedia: {
            title: 'Medien des Verbands',
            subtitle: 'Bilder und Dateien des Verbands',
            whatIs: 'Wofür die Medien da sind',
            whatIsText: 'Hier liegen die Bilder und Dateien des Verbands, etwa das Logo für den Briefkopf seiner '
                + 'Vorlagen und die Bilder in seinem Wiki und seinen Neuigkeiten.',
            uploadTitle: 'Hochladen und ordnen',
            uploadText: 'Dateien werden hier hochgeladen, in Ordner sortiert und mit Tags versehen, genau wie in den '
                + 'Medien einer Wache. Im Editor einer Vorlage stehen sie zur Auswahl.',
            keptText: 'Ein Bild, das eine Vorlage verwendet, gilt als benutzt und wird beim Aufräumen nicht entfernt. '
                + 'Die Dateien zählen zum Speicherplatz des Verbands.',
        },
        clusterDocumentFonts: {
            title: 'Schriftarten des Verbands',
            subtitle: 'Schriften, die alle Wachen des Verbands in ihren Dokumentvorlagen verwenden',
            whatIs: 'Wofür Schriftarten da sind',
            whatIsText: 'Eine Schrift, die der Verband hochlädt, steht allen seinen Wachen zur Verfügung, zum '
                + 'Beispiel die Hausschrift für Bescheinigungen.',
            reachText: 'Hat eine Wache eine eigene Schrift mit demselben Namen, verwendet sie ihre eigene. Schriften '
                + 'der Instanz stehen zusätzlich allen zur Verfügung.',
            uploadTitle: 'Eine Schrift hochladen',
            uploadText: 'Wähle die Datei (.ttf oder .otf), den Familiennamen und den Schnitt. Du bestätigst, dass '
                + 'der Verband die Schrift verwenden und im Vorlageneditor zeigen darf. Zu jedem Schnitt lässt sich '
                + 'eine Webfassung hochladen, in der der Vorlageneditor ihn zeigt.',
            roomText: 'Schriften des Verbands zählen zum Speicherplatz des Verbands.',
            deleteTitle: 'Eine Schrift löschen',
            deleteText: 'Solange eine Vorlage einer Wache die Schrift verwendet, lässt sie sich nicht löschen. Ember '
                + 'nennt dann die Vorlagen.',
        },
        clusterNotifications: {
            title: 'Benachrichtigungen des Verbands',
            subtitle: 'Lies, was dir der Verband meldet, und entscheide, ob er dich per E-Mail erreicht.',
            whatIs: 'Was ist das?',
            whatIsText: 'Der Verband meldet dir Neues, zum Beispiel die Beitrittsanfrage einer Wache oder ein Ablaufdatum, das bald erreicht ist. Du siehst diese Meldungen immer in Ember. Hier stellst du ein, ob sie dir zusätzlich per E-Mail geschickt werden.',
            readTitle: 'Wo lese ich die Meldungen?',
            readText: 'Öffne in der Seitenleiste unter Verband den Punkt Benachrichtigungen. Die Zahl an der Glocke zeigt, wie viele Meldungen du noch nicht gelesen hast. Ein Klick auf eine Meldung öffnet die Seite, um die es geht, und markiert sie als gelesen. Mit "Alle gelesen" markierst du alle auf einmal.',
            howTo: 'Wie schalte ich die E-Mail ein?',
            howToText: 'Öffne in der Seitenleiste unter Verband den Punkt Benachrichtigungen. Schalte den Schalter ein, und die Einstellung ist sofort gespeichert. Mit einem zweiten Klick schaltest du sie wieder aus.',
            whenTitle: 'Wann und in welcher Sprache?',
            whenText: 'Die Meldungen kommen nicht einzeln, sondern gesammelt in einer E-Mail. Sie richtet sich nach der Uhrzeit der Heimat-Wache des Verbands und ist in deren Sprache geschrieben.',
            tip: 'Für neue Mitglieder ist die E-Mail eingeschaltet und bleibt es, bis du sie hier ausschaltest. Deine Wache hat einen eigenen Schalter, der davon nicht berührt wird.',
        },
        clusterStations: {
            title: 'Wachen des Verbands',
            subtitle: 'Wer dazugehört, und wie eine Wache dazukommt.',
            twoWaysTitle: 'Zwei Wege hinein',
            twoWaysText: 'Entweder der Verband legt die Wache selbst an, dann gehört sie ihm von Anfang an. Oder eine bestehende Wache beantragt den Beitritt, dann entscheidet ihr darüber unter Beitrittsanfragen. Ein Verband kann sich eine bestehende Wache nie einfach nehmen.',
            createTitle: 'Eine Wache anlegen',
            createText: 'Name genügt. Die Wache gehört sofort zum Verband und braucht keine Anfrage.',
            releaseTitle: 'Eine Wache entlassen',
            releaseText: 'Beim Entlassen behält die Wache alles Eigene. Ausrüstung, die dem Verband gehört und dort liegt, geht an den Verband zurück, und offene Vorgänge dazu werden abgebrochen.',
            tip: 'Solange dem Verband noch eine Wache angehört, lässt er sich nicht löschen.',
        },
        clusterApplications: {
            title: 'Beitrittsanfragen',
            subtitle: 'Wachen, die dem Verband beitreten möchten.',
            whoTitle: 'Wer fragt an?',
            whoText: 'Nur die Leitung einer Wache kann den Beitritt beantragen. Damit ist sichergestellt, dass die Wache als Ganzes dahintersteht und nicht eine einzelne Person das im Vorbeigehen entscheidet.',
            decideTitle: 'Aufnehmen oder ablehnen',
            decideText: 'Beim Ablehnen gebt ihr einen Grund an, den die Leitung der Wache lesen kann. Eine abgelehnte Wache darf es später erneut versuchen.',
            afterTitle: 'Was nach der Aufnahme passiert',
            afterText: 'Die Wache erscheint sofort in der Liste der Wachen des Verbands, und ihre Leitung wird benachrichtigt.',
            tip: 'Eine Anfrage kann von der Wache zurückgezogen werden, solange ihr nicht entschieden habt.',
        },
        stationCluster: {
            title: 'Verband',
            subtitle: 'Zu welchem Verband eure Wache gehört.',
            whatTitle: 'Was ist ein Verband?',
            whatText: 'Ein Verband ist das Dach über mehreren Wachen, zum Beispiel ein Kreisverband. Er kann Ausrüstung besitzen, die bei euch liegt, und Inhalte teilen, die bei allen ankommen.',
            applyTitle: 'Beitritt beantragen',
            applyText: 'Nur die Leitung der Wache sieht die Schaltfläche und kann den Beitritt beantragen. Wählt den Verband aus und schickt die Anfrage ab. Der Verband entscheidet danach.',
            withdrawTitle: 'Anfrage zurückziehen',
            withdrawText: 'Solange niemand im Verband entschieden hat, könnt ihr die Anfrage zurückziehen. Danach ist die Wache wieder frei für eine andere.',
            leaveTitle: 'Den Verband verlassen',
            leaveText: 'Das entscheidet der Verband, nicht die Wache. Beim Entlassen behaltet ihr alles Eigene; Ausrüstung, die dem Verband gehört, geht an ihn zurück.',
            tip: 'Eine Wache kann immer nur einem Verband angehören und immer nur eine Anfrage offen haben.',
        },
        clusterKnowledge: {
            title: 'Wiki des Verbands',
            subtitle: 'Was der Verband allen Wachen zur Verfügung stellt.',
            whatTitle: 'Wofür ist das da?',
            whatText: 'Dienstanweisungen, Merkblätter, Formulare: alles, was für mehrere Wachen gilt, liegt einmal beim Verband statt in jeder Wache in einer eigenen Fassung.',
            sharingTitle: 'Für alle Wachen, oder für einzelne',
            sharingText: 'Ein Ordner oder Beitrag des Verbands geht beim Anlegen an alle Wachen des Verbands. Wenn etwas nur einige angeht, öffnet ihr am Eintrag "Sichtbarkeit" und wählt die Wachen aus. Ein Ordner gibt seine Auswahl an alles weiter, was darin liegt: ein Beitrag darin kann den Kreis weiter einschränken, aber nicht erweitern.',
            structureTitle: 'Ordner kommen als Ordner an',
            structureText: 'Was ihr in Ordner einsortiert, steht bei den Wachen genauso in Ordnern. Sie erscheinen im Wiki der Wache neben deren eigenen, mit dem Namen des Verbands versehen, und lassen sich öffnen wie jeder andere Ordner.',
            rolesTitle: 'Nur für bestimmte Rollen',
            rolesText: 'In der Sichtbarkeit könnt ihr einen Eintrag zusätzlich auf Rollen begrenzen. Gemeint ist dabei die Rolle, die jemand in seiner eigenen Wache hat: ein Beitrag für die Leitung erreicht die Leitungen der Wachen, an die er gegangen ist.',
            publicTitle: 'Öffentlich, wenn ihr wollt',
            publicText: 'Über dem Wiki steht ein Schalter für ein öffentliches Wiki des Verbands. Ist er aus, bleibt alles nach innen gerichtet. Ist er an, entscheidet ihr je Eintrag, ob er ohne Anmeldung lesbar ist; die Adresse dazu steht neben dem Schalter.',
            eyesTitle: 'Die Augen auf den Kacheln',
            eyesText: 'Ein grünes Auge heißt: dieser Eintrag steht im öffentlichen Wiki. Ein gelbes heißt: er ist geteilt, aber nicht mit allen, also nur mit bestimmten Wachen oder nur für bestimmte Rollen. Kein Auge heißt, dass ihn alle sehen, die das Wiki des Verbands sehen.',
            tip: 'Verlässt eine Wache den Verband, sieht sie die Beiträge nicht mehr. Gelöscht wird nichts.',
        },
        clusterNews: {
            title: 'Neuigkeiten des Verbands',
            subtitle: 'Was der Verband seinen Wachen mitteilt.',
            whatTitle: 'Wofür ist das da?',
            whatText: 'Ein Verband, der Mitglieder und Material verwaltet, aber nichts sagen kann, ist ein halber Verband. Was ihr hier schreibt, erreicht alle Wachen des Verbands.',
            reachTitle: 'Wo es ankommt',
            reachText: 'In den Neuigkeiten jeder Wache, mit dem Verband als Absender. Es wird nichts kopiert: die Wachen lesen dasselbe, was ihr geschrieben habt, über die Verbindung, die der Verband ohnehin zu ihnen hat.',
            authorTitle: 'Wer als Absender steht',
            authorText: 'Eine Neuigkeit trägt eine Unterschrift, und dafür bekommt ihr beim ersten Schreiben einen Namenseintrag auf der eigenen Wache des Verbands. Das ist eine Unterschrift, keine Mitgliedschaft: in keiner Wache des Verbands taucht ihr dadurch auf.',
            tip: 'Verlässt eine Wache den Verband, sieht sie die Beiträge nicht mehr. Gelöscht wird nichts, weil nie etwas kopiert wurde.',
        },
        clusterEvents: {
            title: 'Termine des Verbands',
            subtitle: 'Termine, die in jedem Kalender stehen.',
            whatTitle: 'Wofür ist das da?',
            whatText: 'Eine Kreisübung, eine Jahreshauptversammlung, ein Lehrgang: alles, was mehrere Wachen betrifft, wird einmal angelegt statt in jeder Wache einzeln.',
            reachTitle: 'Wo es ankommt',
            reachText: 'Im Kalender jeder Wache des Verbands, neben deren eigenen Terminen und als Termin des Verbands erkennbar.',
            registrationTitle: 'Anmeldungen',
            registrationText: 'Verlangt der Termin eine Anmeldung, können sich Mitglieder der Wachen anmelden, ohne die Wache zu wechseln. Die Antworten verwaltet ihr hier.',
            tip: 'Ein Termin ohne Anmeldung ist einfach eine Information im Kalender.',
        },
        clusterInventory: {
            title: 'Material des Verbands',
            subtitle: 'Was dem Verband gehört und wo es gerade ist.',
            whatTitle: 'Ein Bestand, viele Orte',
            whatText: 'Das Material des Verbands ist einmal erfasst und bleibt es. Was sich ändert, ist wo es liegt: im Lager des Verbands, bei einer Wache, bei einem Mitglied oder unterwegs. Nichts wird kopiert und nichts wandert zwischen Beständen.',
            usesTitle: 'Führt der Verband überhaupt Material?',
            usesText: 'Wenn nicht, verhalten sich alle Wachen so, als gäbe es keinen Verband über ihnen: sie tauschen und geben zurück in ihren eigenen Abläufen. Das ist Absicht. Eine Kette, die auf einen Knopf wartet, den nie jemand drückt, ist schlimmer als gar keine.',
            stationLimitsTitle: 'Was eine Wache damit darf',
            stationLimitsText: 'Ausgeben, zurücknehmen, einlagern, prüfen, scannen und als verloren melden: alles Aussagen darüber, wo etwas ist. Nicht umbenennen, nicht löschen und nicht weiterverleihen: das sind Aussagen darüber, was es ist, und die gehören dem Eigentümer.',
            tip: 'Verlässt eine Wache den Verband, geht das Material des Verbands zurück in dessen Lager und offene Vorgänge dazu werden abgebrochen.',
        },
        clusterMovements: {
            title: 'Offene Schritte',
            subtitle: 'Vorgänge, die auf eine Antwort des Verbands warten.',
            whatTitle: 'Wofür ist die Liste?',
            whatText: 'Ein Vorgang zwischen Wache und Verband läuft in Schritten, und jeder Schritt gehört der Seite, die ihn wirklich sehen kann. Hier stehen die, die auf euch warten.',
            issueTitle: 'Ausgabe und Rückgabe',
            issueText: 'Bei der Ausgabe schickt ihr Material an eine Wache: erst unterwegs, dann angekommen, sobald die Wache es bestätigt. So weiß jede Seite, was sie selbst gesehen hat, und muss nichts für die andere raten. Die Rückgabe ist derselbe Weg rückwärts.',
            exchangeTitle: 'Tausch',
            exchangeText: 'Der Tausch ist beides zusammen: das alte Stück geht den Rückgabeweg, das neue den Ausgabeweg. Die Jacke eines Mitglieds läuft also Mitglied, Wache, Verband, Wache, Mitglied, und jede Station bestätigt, was sie selbst gesehen hat.',
            tip: 'Was hier steht, kann auch die Wache im Notfall bestätigen. Der Vorgang merkt sich dann, dass es behauptet und nicht bestätigt wurde.',
        },
        clusterFields: {
            title: 'Profilfelder des Verbands',
            subtitle: 'Was der Verband über die Mitglieder seiner Wachen wissen möchte.',
            whatTitle: 'Was ist ein Verbandsfeld?',
            whatText: 'Dieselbe Art Frage, die eine Wache in ihren Profilen stellt, nur vom Verband gestellt. Sie erscheint im Profil jedes Mitglieds an allen Wachen des Verbands, neben den Feldern der Wache selbst und im selben Formular.',
            readonlyTitle: 'Wer die Antwort eintragen darf',
            readonlyText: 'Standardmäßig darf die Wache den Wert lesen, aber nicht ändern: die Frage ist die des Verbands, und er trägt die Antwort ein. Ihr könnt das pro Feld freigeben, dann darf die Wache mitschreiben.',
            limitsTitle: 'Zwei Dinge gehen nicht',
            limitsText: 'Ein Feld für eine Gruppe der Wache, weil der Verband deren Gruppen nicht kennt. Und ein Geburtsdatum, weil jede Wache genau eines davon selbst führt und ein zweites damit kollidieren würde.',
            expiryTitle: 'Ablaufdaten',
            expiryText: 'Ein Ablaufdatum, etwa für einen Führerschein oder eine JuLeiCa, fragt ihr genauso '
                + 'ab wie eine Wache. Im Profil steht es gelb, wenn es bald abläuft, und rot, wenn es '
                + 'abgelaufen ist. Erinnert werden das Mitglied und seine Erziehungsberechtigten, und statt '
                + 'der Mitgliederverwaltung der Wache eure eigene: alle im Verband mit dem Recht '
                + 'Mitgliederverwaltung.',
            releaseTitle: 'Wenn eine Wache den Verband verlässt',
            releaseText: 'Die Antworten werden gelöscht, der Verlauf bleibt. Wer wann was geändert hat, ist nichts, was der Verband beim Gehen mitnimmt.',
            tip: 'Änderungen durch den Verband landen im selben Änderungsverlauf wie die der Wache, damit ein Profil eine Geschichte erzählt und nicht zwei.',
        },
        clusterMovementDetail: {
            title: 'Ein Vorgang des Verbands',
            subtitle: 'Wo ein Stück gerade steht und wer am Zug ist.',
            whatTitle: 'Was hier steht',
            whatText: 'Ein Vorgang ist der Weg, den ein Stück nimmt, in einzelnen Schritten. Diese Seite'
                + ' zeigt alle Schritte, welche schon bestätigt sind und welcher gerade offen ist.',
            stepsTitle: 'Wer bestätigt was',
            stepsText: 'Jede Seite bestätigt nur ihre eigenen Schritte. Ein Schritt, der auf die Wache'
                + ' wartet, wird hier angezeigt, aber nicht angeboten, und umgekehrt.',
            lossTitle: 'Verlustmeldungen',
            lossText: 'Meldet eine Wache ein verlorenes Stück, steht oben, was die Wache und was das Mitglied'
                + ' dazu geschrieben haben, jeweils mit dem Namen dahinter, und der Beleg, falls ihr einen'
                + ' verlangt. Über den Verlust selbst entscheidet ihr nicht, nur über den Ersatz: Ihr schickt'
                + ' einen oder lehnt mit Begründung ab, und vermisst bleibt das Stück so oder so.',
            tip: 'Ein Tausch, der von einer Wache kommt, steht in derselben Liste wie alles andere: von'
                + ' hier aus ist er ein Schritt, der auf euch wartet.',
        },
        clusterInventoryDetail: {
            title: 'Eine Materialart des Verbands',
            subtitle: 'Was zu einer Art gehört und wie viel davon da ist.',
            oneTitle: 'Was hier steht',
            oneText: 'Eine Materialart fasst gleichartige Stücke zusammen, etwa alle Jacken. Diese Seite zeigt die einzelnen Stücke, ihre Größen und die eigenen Felder, die der Verband für sie führt.',
            twoTitle: 'Wem es gehört',
            twoText: 'Alles hier gehört dem Verband, auch wenn es gerade bei einer Wache liegt. Wo ein Stück ist, steht am Stück selbst.',
        },
        clusterInventoryEdit: {
            title: 'Eine Materialart bearbeiten',
            subtitle: 'Größen, eigene Felder und Stücke einer Art.',
            oneTitle: 'Was du hier änderst',
            oneText: 'Name und Beschreibung der Art, welche Größen es gibt und welche eigenen Felder an jedem Stück hängen. Stücke lassen sich hier auch einzeln anlegen.',
            twoTitle: 'Wirkung bei den Wachen',
            twoText: 'Änderungen gelten sofort für alle Stücke, auch für die, die bei einer Wache liegen. Die Wache selbst kann die Beschreibung nicht ändern, weil sie ihr nicht gehört.',
        },
        clusterInventoryItem: {
            title: 'Ein einzelnes Stück',
            subtitle: 'Ein Stück Material des Verbands und sein Weg.',
            oneTitle: 'Was hier steht',
            oneText: 'Die Nummer des Stücks, seine Größe, die eigenen Felder und wo es gerade ist. Darunter steht, welchen Weg es bisher genommen hat.',
            twoTitle: 'Verlust',
            twoText: 'Ein als verloren gemeldetes Stück zählt sofort als verloren. Gefunden lässt sich das wieder zurücknehmen.',
        },
        clusterInventoryStorage: {
            title: 'Das Lager des Verbands',
            subtitle: 'Wie das Material des Verbands eingeräumt ist.',
            oneTitle: 'Behälter',
            oneText: 'Ein Behälter ist ein Ort, in dem Material liegt: ein Regal, eine Kiste, ein Fahrzeug. Behälter können ineinander stehen, damit sich das Lager so abbilden lässt, wie es wirklich aussieht.',
            twoTitle: 'Was hier nicht steht',
            twoText: 'Material, das bei einer Wache liegt, ist in keinem Behälter des Verbands. Es steht unter "Bei den Wachen".',
        },
        clusterInventoryContainer: {
            title: 'Ein Behälter',
            subtitle: 'Was in einem Behälter liegt und was damit passiert ist.',
            oneTitle: 'Inhalt',
            oneText: 'Diese Seite zeigt, was in diesem Behälter liegt, und welche Behälter darin stehen. Stücke lassen sich hinein- und herauslegen.',
            twoTitle: 'Prüfen',
            twoText: 'Ein Behälter lässt sich durchgehen: die Liste zeigt, was drin sein sollte, und du hakst ab, was wirklich da ist.',
        },
        clusterInventoryProcurement: {
            title: 'Beschaffung',
            subtitle: 'Was der Verband bestellt hat und was davon da ist.',
            oneTitle: 'Was hier steht',
            oneText: 'Geplante Anschaffungen mit Menge und Stand. Ist etwas angekommen, wird es hier eingetragen und wandert damit ins Lager des Verbands.',
            twoTitle: 'Danach',
            twoText: 'Angekommenes Material verhält sich wie jedes andere: es lässt sich einräumen, prüfen und an eine Wache geben.',
        },
        clusterInventoryRequirements: {
            title: 'Vorgaben des Verbands',
            subtitle: 'Was jemand an einer Wache haben muss.',
            oneTitle: 'Was eine Vorgabe ist',
            oneText: 'Eine Vorgabe legt fest, welches Material jemand mit einer bestimmten Rolle haben muss. Der Verband stellt sie einmal auf, und sie gilt an allen seinen Wachen.',
            twoTitle: 'Bei der Wache',
            twoText: 'Die Wache sieht die Vorgabe des Verbands neben ihren eigenen, mit einem Hinweis versehen und ohne sie ändern zu können.',
        },
        clusterInventoryChecks: {
            title: 'Behälter prüfen',
            subtitle: 'Nachsehen, ob im Lager alles da ist.',
            oneTitle: 'Was geprüft wird',
            oneText: 'Der Verband prüft Behälter, nicht Personen: sein Material liegt in Kisten und Regalen, nicht bei Trägern. Diese Seite listet die Behälter und wann sie zuletzt durchgegangen wurden.',
            twoTitle: 'Ablauf',
            twoText: 'Eine Prüfung geht den Behälter Stück für Stück durch. Was fehlt, lässt sich dabei gleich als verloren melden.',
        },
        clusterInventoryCheckWalk: {
            title: 'Einen Behälter durchgehen',
            subtitle: 'Der Durchgang durch einen Behälter.',
            oneTitle: 'Wie es geht',
            oneText: 'Die Liste zeigt, was in diesem Behälter sein sollte. Du hakst ab, was da ist, und meldest, was fehlt. Gefundenes, das nicht auf der Liste steht, lässt sich ebenfalls eintragen.',
            twoTitle: 'Am Ende',
            twoText: 'Das Ergebnis wird festgehalten, damit beim nächsten Mal sichtbar ist, was sich verändert hat.',
        },
        clusterInventoryStatistics: {
            title: 'Zahlen zum Material',
            subtitle: 'Wie viel Material der Verband hat und wo es steht.',
            oneTitle: 'Was gezählt wird',
            oneText: 'Alles, was dem Verband gehört: wie viel im eigenen Lager liegt, wie viel bei den Wachen ist und wie viel als verloren gilt.',
            twoTitle: 'Was hier nicht steht',
            twoText: 'Auswertungen über den ganzen Verband hinweg sind eine eigene Sache und gehören nicht hierher. Diese Seite zeigt wie viel, nicht wie gut.',
        },
        clusterInventoryDispatch: {
            title: 'Material ausgeben',
            subtitle: 'Aus dem Lager des Verbands an eine seiner Wachen.',
            whatTitle: 'Was hier passiert',
            whatText: 'Ihr gebt Material aus dem Lager des Verbands an eine Wache. Alles, was ihr'
                + ' auswählt, geht in einer Sendung: die Wache bestätigt einmal den Eingang, nicht jedes'
                + ' Teil einzeln, und ihr verfolgt einen Vorgang statt zwanzig.',
            pickTitle: 'Wache und Teile wählen',
            pickText: 'Erst die Wache, dann die Teile. Über „Alle" nehmt ihr ein ganzes Inventar auf'
                + ' einmal, was der übliche Fall ist, wenn eine Gruppe ausgestattet wird.',
            storeText: 'Angeboten wird nur, was gerade im Lager liegt. Was schon bei einer Wache ist,'
                + ' unterwegs oder vermisst, steht gar nicht erst auf der Liste.',
            chainTitle: 'Der Ablauf dahinter',
            chainText: 'Ausgeben beginnt bei euch: ihr schickt, die Wache bestätigt. Dafür braucht der'
                + ' Verband einen eigenen Ablauf für Ausgaben. Fehlt er, weist euch die Seite darauf hin, und ihr'
                + ' legt ihn in den Materialeinstellungen an.',
            tip: 'Bis die Wache bestätigt, gilt die Sendung an beiden Enden als unterwegs. Ihr seht sie'
                + ' unter „Offene Schritte" der Wache und in eurer eigenen Liste wieder.',
        },
        clusterInventoryOut: {
            title: 'Material bei den Wachen',
            subtitle: 'Wo das Material des Verbands gerade ist.',
            whatTitle: 'Was hier steht',
            whatText: 'Diese Seite zeigt alles, was dem Verband gehört und gerade nicht in seinem eigenen'
                + ' Lager liegt, nach Wache gruppiert. Trägt jemand an der Wache ein Stück, steht sein Name'
                + ' daneben.',
            custodyTitle: 'Unterwegs',
            custodyText: 'Ein Stück auf dem Weg gilt an beiden Enden als unterwegs, bis die Wache den'
                + ' Eingang bestätigt. So weiß der Verband, wann er abgeschickt hat, und die Wache, wann'
                + ' es angekommen ist, und keiner muss für den anderen raten.',
            tip: 'Was hier fehlt, liegt im Lager. Der Reiter Lager zeigt es.',
        },
        clusterInventorySettings: {
            title: 'Materialeinstellungen des Verbands',
            subtitle: 'Was der Verband über Material entscheidet.',
            moduleTitle: 'Material im Verband führen',
            moduleText: 'Ist das aus, verhalten sich alle Wachen so, als gäbe es keinen Verband über ihnen,'
                + ' wenn es um Material geht. Diese Einstellung gehört zu den Modulen und ist deshalb an'
                + ' das entsprechende Recht gebunden.',
            flowsTitle: 'Abläufe',
            flowsText: 'Ein Ablauf beschreibt, welche Schritte ein Vorgang geht und wer welchen Schritt'
                + ' bestätigt. Wer das Material des Verbands führt, legt sie an.',
            lossTitle: 'Verlustmeldungen',
            lossText: 'Meldet eine Wache euch ein verlorenes Teil, fragt sie damit Ersatz an. Hier legt ihr fest,'
                + ' was so eine Meldung mitbringen muss: nichts weiter, eine Notiz der Wache oder zusätzlich'
                + ' einen Beleg. Fehlt etwas davon, kommt die Meldung gar nicht erst bei euch an.',
            lossDecideText: 'Über den Verlust selbst entscheidet ihr nicht, der ist bereits passiert und'
                + ' festgehalten. Ihr entscheidet über den Ersatz: Ihr schickt einen oder lehnt mit Begründung'
                + ' ab. Vermisst bleibt das Teil so oder so.',
            tagsTitle: 'Wörter empfehlen',
            tagsText: 'Ein Tag fasst Dinge zusammen, die zusammengehören, ohne gleich zu sein: die'
                + ' Funkgeräte, die Ladestation und die Antenne. Hier schlagt ihr euren Abteilungen Wörter'
                + ' dafür vor, wahlweise allen oder nur einer Gruppe von Abteilungen.',
            tagsStandsBesideText: 'Ein Vorschlag ersetzt nie das Wort einer Abteilung. Verglichen wird ohne'
                + ' Rücksicht auf Groß- und Kleinschreibung, also meinen beide ohnehin dasselbe, und jede'
                + ' Abteilung zeigt weiter ihre eigene Schreibweise. Zieht ihr einen Vorschlag zurück,'
                + ' ändert sich bei den Abteilungen nichts.',
            tip: 'Wer nur eines der beiden Rechte hat, sieht auf dieser Seite nur den zugehörigen Teil.',
        },
        clusterMemberDetail: {
            title: 'Ein Mitglied einer Wache',
            subtitle: 'Was von einer Person erfragt wird und wer es beantworten darf.',
            whatTitle: 'Was hier steht',
            whatText: 'Diese Seite zeigt alle Angaben zu einer Person an einer Wache des Verbands.'
                + ' Fragen der Wache und Fragen des Verbands stehen zusammen in einem Formular,'
                + ' damit du nicht zwischen zwei Ansichten wechseln musst.',
            originTitle: 'Wessen Frage ist das?',
            originText: 'Jede Antwort wird dorthin zurückgeschrieben, wo ihre Frage gestellt wurde.'
                + ' Eine Frage der Wache bleibt bei der Wache, eine Frage des Verbands beim Verband.'
                + ' Für die Person ändert sich dadurch nichts, sie sieht weiterhin ein Formular.',
            documentsTitle: 'Dokumente',
            documentsText: 'Unter den Angaben steht, was zu der Person abgelegt ist, als Kacheln wie an'
                + ' der Wache. Ein Klick öffnet das Dokument mit Vorschau. Der Verband liest diese'
                + ' Dokumente und legt neue dazu; ein abgelegtes Dokument gehört der Wache, an der die'
                + ' Person ist, und bleibt dort, wenn die Wache den Verband verlässt. Es nennt dich mit'
                + ' Namen als die Person, die es abgelegt hat. Taggen, auf weitere Personen legen und'
                + ' entfernen bleibt Sache der Wache.',
            limitsTitle: 'Was nicht geht',
            limitsText: 'Die eigene Mitgliedschaft und die Wachleitung lassen sich vom Verband aus nicht'
                + ' bearbeiten. In der Liste tragen diese Zeilen deshalb keine Schaltfläche, sondern'
                + ' den Grund.',
            tip: 'Eine Frage des Verbands, die für die Wache gesperrt ist, kannst du hier trotzdem'
                + ' beantworten: die Sperre gilt der Wache, nicht dem Verband.',
        },
        clusterMembers: {
            title: 'Mitglieder des Verbands',
            subtitle: 'Wer für den Verband handelt.',
            whatTitle: 'Was ist ein Verbandsmitglied?',
            whatText: 'Ein Konto, das für den Verband handeln darf. Es wird dadurch in keiner Wache Mitglied, taucht in keiner Mitgliederliste auf und betritt keine Wachen-Seite.',
            typesTitle: 'Zwei Rollen',
            typesText: 'Ein Mitglied darf sehen, was ihm freigegeben wurde. Eine Verwaltung darf alles im Verband, auch weitere Mitglieder aufnehmen und Rechte vergeben.',
            separateTitle: 'Getrennt von der Wache',
            separateText: 'Wer den Verband verwaltet, ist deswegen in keiner Wache angemeldet, und wer eine Wache leitet, hat deswegen keine Rechte im Verband. Beides muss getrennt vergeben werden.',
            requestsTitle: 'Adressen mit einem Konto',
            requestsText: 'Gibt es zu der Adresse schon ein Konto, wird die Person zuerst gefragt. Sie sieht die Anfrage nach ihrer nächsten Anmeldung und bekommt eine Mail, wenn die Installation Mails versendet. Erst wenn sie zustimmt, gehört sie mit der gewählten Rolle zum Verband, und die Verwaltung bekommt Bescheid. Bis dahin steht die Anfrage unter Anfragen und der Verband erreicht das Konto nicht.',
            sendAgainTitle: 'Erneut senden',
            sendAgainText: 'Unter Anfragen steht, ob eine Anfrage wartet, abgelehnt wurde oder nach 30 Tagen abgelaufen ist. Eine wartende oder abgelaufene Anfrage lässt sich einmal am Tag erneut senden. Eine abgelehnte nicht, denn das ist die Antwort der Person.',
            tip: 'Gibt es zu der Adresse noch kein Konto, fragt der Dialog nach Vor- und Nachnamen, legt eines an und verschickt eine Einladung zum Passwort setzen.',
        },
        clusterMemberGroups: {
            title: 'Gruppen',
            subtitle: 'Rechte an mehrere auf einmal geben.',
            whatTitle: 'Wofür eine Gruppe?',
            whatText: 'Statt zehn Leuten einzeln dieselben Rechte zu geben, bekommt die Gruppe sie einmal und die zehn Leute kommen hinein.',
            howToTitle: 'Anlegen und füllen',
            howToText: 'Name vergeben, Rechte ankreuzen, Mitglieder ankreuzen, speichern. Wer aus der Gruppe genommen wird, verliert die Rechte der Gruppe sofort wieder, und wird eine Gruppe gelöscht, gilt das für alle in ihr. Anlegen, ändern und löschen kann nur, wer den Verband verwaltet; alle anderen sehen die Gruppen nur.',
            threeWaysTitle: 'Drei Wege zu einem Recht',
            threeWaysText: 'Ein Mitglied hält ein Recht, weil seine Rolle es mitbringt, weil es ihm einzeln gegeben wurde, oder weil eine seiner Gruppen es trägt. Auf der Mitgliedsseite steht, was woher kommt.',
            tip: 'Was eine Rolle mitbringt, lässt sich beim einzelnen Mitglied nicht wegnehmen. Dafür ändert man die Rolle.',
        },
        clusterStationGroups: {
            title: 'Wachgruppen',
            subtitle: 'Wachen zusammenfassen, die dieselbe Arbeit machen.',
            whatTitle: 'Wofür eine Wachgruppe?',
            whatText: 'Nicht jede Wache des Verbands macht dieselbe Arbeit. Eine Wachgruppe fasst die zusammen, die es tun, damit der Verband etwas nur von ihnen wissen will statt von allen.',
            howToTitle: 'Anlegen und füllen',
            howToText: 'Name vergeben, speichern, dann rechts die Wachen anklicken, die hineingehören. Eine Wache, die den Verband verlässt, fällt aus allen Gruppen heraus.',
            overlapTitle: 'Eine Wache in mehreren Gruppen',
            overlapText: 'Nach Region und nach Ausstattung sind zwei verschiedene Fragen an dieselbe Wache, also darf sie in beiden Gruppen stehen. Eine Wachgruppe verteilt keine Rechte, sie legt nur fest, wen etwas betrifft.',
            tip: 'Eine Gruppe, an der Profilfelder hängen, lässt sich nicht löschen. Erst die Felder umhängen, dann die Gruppe.',
        },
        clusterMemberManagement: {
            title: 'Mitglieder der Wachen',
            subtitle: 'Die Leute an allen Wachen des Verbands.',
            whatTitle: 'Wofür ist das da?',
            whatText: 'Damit jemand die Leute an dreißig Wachen sehen und bearbeiten kann, ohne sich an dreißig Wachen anzumelden. Die Wachen behalten dabei ihre eigene Verwaltung: dieser Zugang kommt dazu, er ersetzt nichts.',
            guardrailTitle: 'Zwei Dinge sind nie erlaubt',
            guardrailText: 'Die eigene Mitgliedschaft an einer Wache des Verbands bearbeiten, und die Leitung einer Wache bearbeiten. Das erste verhindert, dass sich jemand über den Verband selbst befördert; das zweite, dass der Verband die eine Person entmachtet, die für die Wache sprechen kann.',
            createTitle: 'Jemanden aufnehmen',
            createText: 'Über „Mitglied aufnehmen" nehmt ihr jemanden an einer Wache des Verbands auf. Zuerst wird die Wache gefragt: ein Mitglied gehört zu einer Wache, und der Verband tritt hier nur für sie auf. Danach folgt, was die Wache auf ihrem eigenen Bildschirm fragt.',
            createNoLoginText: 'Wer sich nicht anmelden soll, bekommt eine Adresse, an die keine Post geht, genau wie an der Wache selbst. Was der Verband darüber hinaus fragt, wird auf der Seite der Person beantwortet.',
            ceilingTitle: 'Sonst keine Grenze',
            ceilingText: 'Alles andere darf vergeben werden, bis hinauf zur Wach-Administration. Das Vertrauen liegt bei denen, die diese Rolle vergeben haben.',
            tip: 'Ehemalige Mitglieder sind ausgeblendet, bis ihr sie ausdrücklich einblendet.',
        },
        clusterModules: {
            title: 'Module',
            subtitle: 'Was die Wachen des Verbands nutzen dürfen.',
            whatTitle: 'Was macht das Abschalten?',
            whatText: 'Die Liste zeigt jedes Modul, das eine Wache haben kann, die Dokumentenablage eingeschlossen. Ein hier abgeschaltetes Modul steht der Wache nicht zur Verfügung. In der Wache erscheint es weiterhin in der Liste, aber gesperrt und mit dem Hinweis, wer es abgeschaltet hat.',
            groupsTitle: 'Für alle oder für eine Wachgruppe',
            groupsText: 'Habt ihr Wachgruppen angelegt, steht über den Schaltern eine Reihe von Reitern: einer für alle Wachen und einer je Gruppe. Abschaltungen addieren sich, sie heben sich nie auf. Eine Wache verliert ein Modul, wenn ihr es für alle abschaltet oder für eine Gruppe, in der sie steht. Umgekehrt geht es nicht: über eine Gruppe könnt ihr nichts wieder freigeben, was für alle abgeschaltet ist.',
            effectTitle: 'Was die Wache noch selbst entscheidet',
            effectText: 'Alles, was ihr nicht abschaltet, bleibt die Entscheidung der Wache. Eine Wache, die ein Modul ohnehin nicht nutzt, hat es weiterhin selbst ausgeschaltet und bekommt es beim Freigeben nicht ungefragt zurück.',
            dataTitle: 'Was mit den Daten passiert',
            dataText: 'Nichts wird gelöscht. Das Modul ist nur nicht mehr erreichbar, und alles darin ist unverändert wieder da, sobald ihr es freigebt oder die Wache den Verband verlässt.',
            tip: 'Wachen, die das Modul gerade genutzt haben, werden über das Abschalten benachrichtigt.',
        },
        clusterLookAndFeel: {
            title: 'Erscheinungsbild',
            subtitle: 'Wie die Wachen des Verbands aussehen.',
            whatTitle: 'Vorgabe oder Sperre',
            whatText: 'Was ihr setzt, wird bei allen Wachen des Verbands übernommen. Ohne Sperre ist es nur der Ausgangspunkt: die Wache darf es danach ändern. Mit Sperre bleibt die Einstellung in der Wache sichtbar, aber nicht änderbar.',
            locksTitle: 'Vier getrennte Sperren',
            locksText: 'Farbschema, eigene Farben, Stil und Logo werden einzeln gesperrt. So könnt ihr zum Beispiel das Logo festlegen und die Farben freilassen.',
            membersTitle: 'Was bei der Wache bleibt',
            membersText: 'Ob einzelne Mitglieder sich ein eigenes Farbschema wählen dürfen, entscheidet weiterhin die Wache. Das ist eine Frage über die Leute dort, nicht darüber, wie der Verband aussehen möchte.',
            tip: 'Beim Verlassen des Verbands behält die Wache das zuletzt gesetzte Aussehen und darf es wieder ändern.',
        },
        clusterStorage: {
            title: 'Speicherplatz',
            subtitle: 'Wie der Verband seinen Platz verteilt.',
            poolTitle: 'Der Topf',
            poolText: 'Die Instanz gibt dem Verband einen Gesamtplatz. Was ihr an eure Wachen verteilt, muss zusammen hineinpassen. Ohne Obergrenze gibt es nichts zu rechnen.',
            handOutTitle: 'Verteilen',
            handOutText: 'Jede Wache bekommt so viel Platz, wie ihr ihr zuteilt, in sieben Maßen: gesamt, Wiki-Dateien, Board-Anhänge, Bilder, Seiten-Dateien, größte Einzeldatei und größtes Einzelbild. Ein Maß, das ihr offen lasst, fällt auf euren Standard zurück, und das eigene Lager des Verbands wird verteilt wie jede Wache.',
            defaultsTitle: 'Standard für alle Wachen',
            defaultsText: 'Der Standard gilt für jede Wache, der ihr nichts Eigenes zugeteilt habt, und zählt nicht gegen den Topf: er ist kein Versprechen an eine bestimmte Wache. Was ihr offen lasst, überlasst ihr der Instanz.',
            tiersTitle: 'Vorlagen',
            tiersText: 'Eine Vorlage ist ein Satz aus allen sieben Maßen, den ihr mehreren Wachen auf einmal geben könnt. Ändert ihr eine Vorlage später, bleiben die Wachen, die sie schon bekommen haben, bei ihren Zahlen: Zuteilen ist ein Vorgang, kein Abonnement.',
            backendTitle: 'Eigener Speicherort',
            backendText: 'Ein Verband kann seine Wachen auf einen eigenen Speicherort verweisen. Eine Wache, die selbst einen eingerichtet hat, behält ihren: wer sich die Mühe gemacht hat, hat es so gemeint.',
            tip: 'Der Gesamtplatz wird von der Instanz vergeben, nicht vom Verband selbst.',
        },
        clusterStorageBackend: {
            title: 'Eigener Speicher',
            subtitle: 'Wo die Dateien des Verbands und seiner Wachen liegen.',
            reachTitle: 'Wofür der Speicher gilt',
            reachText: 'Der Verband entscheidet zweierlei: wofür sein Speicher gilt und ob eine Wache selbst etwas ändern darf. Gilt er für nichts, liegt alles beim Standard der Instanz. Gilt er für die eigenen Dateien, liegt der Ablageort des Verbands dort. Gilt er für alle Wachen, gehören auch deren Dateien dorthin.',
            lockTitle: 'Wer verschieben darf',
            lockText: 'Offen darf eine Wache eigenen Speicher mitbringen und wieder darauf verzichten. Wer seinen Speicher selbst zahlt, ist an kein Kontingent gebunden und fällt damit aus dem Topf des Verbands. Gesperrt entscheidet allein der Verband, und die Seite der Wache ist nur noch zum Lesen da.',
            placementsTitle: 'Entscheiden und verschieben',
            placementsText: 'Eine Entscheidung ist sofort geschrieben, eine Kopie braucht Zeit. Deshalb wird nichts von allein verschoben: die Liste zeigt für jede Wache, wo ihre Dateien liegen und wo sie liegen sollen, und ihr verschiebt sie einzeln. Eine Wache, deren Kopie fehlschlägt, könnt ihr erneut verschieben, ohne die anderen anzufassen.',
            credentialsTitle: 'Zugangsdaten und Umzüge',
            credentialsText: 'Zeigt die neue Konfiguration auf dasselbe Ziel, werden nur die Zugangsdaten erneuert und niemand zieht um. Zeigt sie woanders hin, gilt ab sofort der neue Ort, und alle, die noch auf dem alten liegen, stehen als zu verschieben in der Liste. Der alte Ort bleibt lesbar, bis die letzte Wache ihn verlassen hat, und wird danach mit seinen Zugangsdaten gelöscht.',
            historyTitle: 'Verlauf',
            historyText: 'Unter "Letzte Änderungen" steht, was mit dem Speicher des Verbands geschehen ist: wer ihn eingerichtet, geändert oder aufgegeben hat, wer die Entscheidung geändert hat, welche Wache wann verschoben wurde und was abgelehnt wurde. Ein Umzug, den der Verband für eine Wache anstößt, steht auch im Verlauf der Wache. Bevor Dateien verschoben werden oder der Speicher aufgegeben wird, fragt die Seite noch einmal nach.',
            joinLeaveTitle: 'Beitritt und Austritt',
            joinLeaveText: 'Nimmt der Verband eine Wache auf, während sein Speicher für alle Wachen gilt, werden ihre Dateien vorher kopiert und die Aufnahme erst danach geschrieben. Beim Austritt geht es umgekehrt. Klappt die Kopie nicht, passiert gar nichts: lieber kein Beitritt als ein Beitritt ohne Dateien.',
            tip: 'Gebt ihr den Speicher auf, verschwindet nichts. Wer noch darauf liegt, kommt einzeln zurück auf den Standard der Instanz.',
        },
        adminClusters: {
            title: 'Verbände',
            subtitle: 'Verbände auf dieser Instanz anlegen und entfernen.',
            whatTitle: 'Was ist ein Verband?',
            whatText: 'Ein Verband fasst mehrere Wachen unter einem gemeinsamen Dach zusammen, zum Beispiel einen Kreisverband mit seinen Ortsgruppen. Er hat eigene Mitglieder und eigene Rechte, getrennt von denen der Wachen.',
            createTitle: 'Einen Verband anlegen',
            createText: 'Name und Beschreibung genügen. Ember legt dazu automatisch eine verborgene Wache an, über die der Verband auftritt. Sie taucht weder im Verzeichnis noch in den Statistiken auf.',
            deleteTitle: 'Einen Verband entfernen',
            deleteText: 'Entfernen lässt sich nur ein Verband, dem keine Wache mehr angehört. Löse zuerst alle Wachen vom Verband, danach kann er weg.',
            tip: 'Nur Administratoren dieser Instanz legen Verbände an. Wer den Verband danach verwaltet, wird im Verband selbst bestimmt.',
        },
        adminDocumentFonts: {
            title: 'Schriftarten der Instanz',
            subtitle: 'Schriften, die jede Wache in ihren Dokumentvorlagen verwenden kann',
            whatIs: 'Wofür Schriftarten da sind',
            whatIsText: 'Eine Schrift, die hier hochgeladen wird, steht jeder Wache und jedem Verband dieser Instanz '
                + 'für Dokumentvorlagen zur Verfügung.',
            reachText: 'Hat ein Verband oder eine Wache eine Schrift mit demselben Namen, gilt deren eigene.',
            uploadTitle: 'Eine Schrift hochladen',
            uploadText: 'Wähle die Datei (.ttf oder .otf), den Familiennamen und den Schnitt und bestätige, dass die '
                + 'Schrift so verwendet und im Vorlageneditor gezeigt werden darf. Zu jedem Schnitt lässt sich eine '
                + 'Webfassung hochladen, in der der Vorlageneditor ihn zeigt. Schriften der Instanz zählen zu keinem '
                + 'Speicherplatz.',
            deleteTitle: 'Eine Schrift löschen',
            deleteText: 'Solange eine Vorlage irgendeiner Wache die Schrift verwendet, lässt sie sich nicht löschen.',
        },
        adminLegal: {
            title: 'Rechtliche Dokumente',
            subtitle: 'Datenschutz, Nutzungsbedingungen, Einwilligung und Impressum verwalten.',
            whatTitle: 'Was sind rechtliche Dokumente?',
            whatText: 'Bearbeite die Datenschutzerklärung, Nutzungsbedingungen, Einwilligungserklärung und das Impressum. Ändern sich Datenschutzerklärung, Nutzungsbedingungen oder Einwilligung, müssen Nutzer erneut zustimmen.',
            howToTitle: 'Wie bearbeitest du ein Dokument?',
            howToText: 'Wähle oben den passenden Tab aus (z.B. Datenschutz). Ein Dokument besteht aus Abschnitten in Markdown. Du kannst sie bearbeiten, ein- und ausblenden, verschieben, löschen oder neue anlegen, und über „Vorschau" das Ergebnis prüfen. Jede gespeicherte Änderung ergibt automatisch eine neue Version.',
            languagesTitle: 'Sprachen',
            languagesText: 'Jede Sprache hat einen eigenen Tab, weitere legst du über „Sprache hinzufügen" an. Fehlt ein Dokument in einer Sprache, wird der deutsche Text gezeigt, und gibt es gar keinen, die mitgelieferte Vorlage.',
            importTitle: 'Dokument importieren',
            importText: 'Über „Dokument importieren" übernimmst du einen fertigen Text als Datei (.md, .txt, .docx, .odt, .rtf, .html, .epub) oder eingefügt. Ember teilt ihn in Abschnitte auf, und in den Nutzungsbedingungen werden die Paragraphen selbst durchnummeriert.',
            templatesTitle: 'Mitgelieferte Vorlagen laden',
            templatesText: 'Über „Vorlage laden" holst du dir die Abschnitte, die Ember für die gewählte Sprache mitliefert, einzeln oder alle auf einmal. Abschnitte mit „Standardmäßig aus" sind Alternativen, etwa einer je Mailanbieter, und werden bei „Alle auswählen" übersprungen. Ein Abschnitt mit gleichem Namen wird dabei überschrieben, alle anderen bleiben stehen. Gespeichert wird erst, wenn du auf Speichern klickst.',
            placeholdersTitle: 'Platzhalter statt fester Angaben',
            placeholdersText: 'Setze einen Namen in doppelte geschweifte Klammern, etwa für den Namen oder die Anschrift des Betreibers, und trage den Wert einmal unter „Platzhalter" ein. Ember findet die Platzhalter selbst, egal in welchem Dokument oder welcher Sprache sie stehen, und setzt überall denselben Wert ein. Ein Platzhalter ohne Wert bleibt im Text sichtbar, damit dir nichts durchrutscht - die mitgelieferte Impressum-Vorlage ist genau so aufgebaut.',
            generatedTitle: 'Der Abschnitt zur Speicherung im Browser',
            generatedText: 'Datenschutzerklärung und Einwilligung enthalten einen Abschnitt, der jeden Wert auflistet, den die Anwendung im Browser ablegt, und warum sie ihn braucht. Diesen Abschnitt erzeugt Ember selbst - du kannst ihn nicht bearbeiten oder löschen, sondern nur ein- und ausblenden und an eine andere Stelle schieben. Kommt ein Wert hinzu, aktualisiert sich der Text von allein. Eine neue Zustimmung verlangt Ember dafür nur, wenn eine neue Art von Daten hinzukommt, nicht für jeden einzelnen Wert. Das gilt für die Datenschutzerklärung genauso wie für die Einwilligung.',
            exampleTitle: 'So sieht die Seite aus',
            editorPlaceholder: 'Hier steht der Inhalt des Dokuments...',
            tip: 'Tipp: Ändert sich der deutsche Text von Datenschutzerklärung, Nutzungsbedingungen oder Einwilligung, werden Nutzer um erneute Zustimmung gebeten. Das gilt auch für einen geänderten Platzhalterwert, ein- oder ausgeblendete oder verschobene Abschnitte und den erzeugten Abschnitt zur Speicherung im Browser. Das Impressum und andere Sprachen lösen keine neue Zustimmung aus.',
        },
        adminMailing: {
            title: 'E-Mail-Konfiguration',
            subtitle: 'E-Mail-Versand und Anbieter konfigurieren.',
            whatTitle: 'Was ist die E-Mail-Konfiguration?',
            whatText: 'Hier legst du fest, über welche Anbieter Ember Mails verschickt: einen eigenen Server oder Dienste wie RapidMail, Twilio, Sweego und Brevo. Du kannst mehrere Anbieter untereinander eintragen und per Ziehen oder Pfeil sortieren. Fällt einer aus, übernimmt der nächste. Ohne Eintrag bleibt jede Mail liegen.',
            fieldsTitle: 'Welche Felder gibt es?',
            fieldsText: 'Jeder Anbieter hat eigene Angaben: Absender-Adresse, Absender-Name, Versuche und Tageslimit (0 heißt ohne Limit). Beim eigenen Server und bei Sweego trägst du zusätzlich Server, Port und Verschlüsselung ein. Mit „Testmail senden" prüfst du einen Anbieter an eine Adresse deiner Wahl. Das Benachrichtigungsintervall gilt für die ganze Instanz und steht in einem eigenen Kasten.',
            webhookTitle: 'Rückmeldungen zur Zustellung',
            webhookText: 'Ein Anbieter bestätigt beim Versand nur, dass er die Mail übernommen hat. '
                + 'Ob sie ankommt, entscheidet sich danach zwischen ihm und dem Empfängerserver - '
                + 'und ohne Rückkanal erfährt Ember davon nichts: Eine später abgewiesene Mail steht '
                + 'weiterhin als versendet da. Trage deshalb die angezeigte Adresse bei deinem '
                + 'Anbieter als Webhook ein, bei Brevo unter Einstellungen → Transaktionsbezogene '
                + 'E-Mails → Webhook. '
                + 'Danach zeigt Ember zu jeder Mail, ob sie zugestellt, weich abgewiesen, hart '
                + 'abgewiesen oder blockiert wurde. Rückmeldungen gibt es für Brevo, Sweego und '
                + 'Twilio, und jeder Anbieter in der Liste hat eine eigene Adresse.',
            webhookKeyText: 'Den Schlüssel in der Adresse erzeugt Ember selbst; du musst dir keinen '
                + 'ausdenken und keinen verwahren. Er gilt für die ganze Instanz und lässt sich '
                + 'ersetzen, falls die Adresse in falsche Hände geraten ist - die alte gilt dann '
                + 'sofort nicht mehr, und du trägst die neue beim Anbieter nach.',
            exampleTitle: 'So sieht die Seite aus',
            stationsTitle: 'Wachen über die Instanz',
            stationsText: 'Wachen können ihre Mails über die Anbieter der Instanz verschicken, nach ihren eigenen. Im Kasten „Wachen mit den Anbietern der Instanz" hakst du Wachen an und gibst sie frei oder entziehst die Freigabe. Für jede Wache lässt sich eine feste Höchstzahl an Mails pro Tag setzen. Eine einzelne Wache stellst du auch auf ihrer Seite unter Wachen ein.',
            shareText: 'Der „Anteil aller Wachen in Prozent" legt fest, wie viel Prozent vom Tageslimit jedes Anbieters alle Wachen zusammen nutzen dürfen, etwa 50 % von 300 Mails, also 150 Mails am Tag. Der Rest bleibt für die Mails der Instanz frei, etwa für Passwort-Links. Bei einem Anbieter ohne Tageslimit gilt nur die feste Höchstzahl der einzelnen Wache.',
            tip: 'Tipp: Schicke dir nach dem Speichern mit „Test-Mail an mich senden" eine Test-E-Mail, bevor du Einladungen versendest.',
        },
        adminStationsOverview: {
            title: 'Administration - Wachen',
            subtitle: 'Wachen, Anträge und Einstellungen verwalten.',
            whatIs: 'Was ist dieser Bereich?',
            whatIsText: 'Hier verwaltest du alles rund um Wachen. Du kannst neue Wachen erstellen, bestehende bearbeiten und Anträge auf neue Wachen prüfen.',
            pagesTitle: 'Was gibt es hier?',
            pageStations: 'Wachen - Zeigt alle Wachen der Plattform. Du kannst Wachen erstellen, bearbeiten und löschen.',
            pageApplications: 'Anträge - Personen können beantragen, dass eine neue Wache erstellt wird. Hier prüfst du diese Anträge.',
            pageSettings: 'Einstellungen - Systemweite Einstellungen für die Plattform.',
            dummyTitle: 'Wachen',
            dummyCreate: 'Neue Wache',
            tip: 'Beim Erstellen einer Wache kannst du direkt einen Manager zuweisen. Die Person erhält dann eine Einladung per E-Mail.',
        },
        adminFirstStation: {
            title: 'Die erste Wache gründen',
            subtitle: 'Der erste Schritt nach der Installation.',
            whatIs: 'Warum diese Seite?',
            whatIsText: 'Eine frisch installierte Instanz legt nur ihren Administrator an und keine Wache. So trägt die erste Wache von Anfang an den Namen, den ihr wählt, statt eines Platzhalters. Solange die Instanz keine Wache hat, führt die Anmeldung als Administrator hierher, und die Übersicht der Verwaltung weist darauf hin.',
            howTo: 'Wie gründe ich die Wache?',
            howToText: 'Gib den Namen der Wache ein und klicke auf „Wache gründen". Du wirst ihr Verwalter und Besitzer.',
            afterTitle: 'Wie geht es weiter?',
            afterText: 'Gleich danach öffnet sich die Einrichtung der neuen Wache: Adresse, Module, Rechte, Gruppen und die Frage, wie die Wache im Verzeichnis gelistet wird. Neu gegründete Wachen sind zunächst öffentlich gelistet; das kannst du im Schritt zur Sichtbarkeit ändern.',
            tip: 'Diese Seite gibt es nur, solange die Instanz keine Wache hat. Weitere Wachen legst du unter „Wachen verwalten" an. Instanzen, die schon länger laufen, behalten ihre bisherigen Wachen.',
        },
        adminStations: {
            title: 'Wachen verwalten',
            subtitle: 'Alle Wachen der Plattform mit ihrem Stand, anlegen, bearbeiten und an die Einrichtung erinnern.',
            whatIs: 'Was sind Wachen?',
            whatIsText: 'Jede Wache ist eine eigenständige Einheit auf der Plattform - mit eigenen Mitgliedern, Gruppen, Terminen und Inventar. Als Admin verwaltest du alle Wachen.',
            listTitle: 'Was die Liste zeigt',
            listText: 'Zu jeder Wache siehst du ihr Logo, den Namen, ihren Stand und wie viele Mitglieder sie hat. Archivierte Mitglieder zählen dabei nicht mit. Dazu kommen der Verbund, falls sie in einem ist, und wer sie verwaltet. Hat eine Wache kein Logo, stehen dort ihre Anfangsbuchstaben.',
            statesTitle: 'Der Stand einer Wache',
            statesText: '„Eingerichtet" heißt, die Verwaltung hat die Einrichtung abgeschlossen. „In Einrichtung" heißt, die Verwaltung kann sich anmelden, ist mit der Einrichtung aber noch nicht fertig.',
            statesWaitingText: '„Wartet auf Verwaltung" heißt, die Verwaltung kann sich noch nicht anmelden: Sie hat noch kein Passwort gewählt oder ihre Adresse nicht bestätigt. „Ohne Verwaltung" heißt, es ist noch niemand eingetragen.',
            filterTitle: 'Filtern und Ansicht',
            filterText: 'Mit den Knöpfen oben links wählst du, welche Wachen du siehst: alle, die eingerichteten, die auf Einrichtung warten, oder die ohne Verwaltung. „Warten auf Einrichtung" zeigt die Wachen, die „Wartet auf Verwaltung" oder „In Einrichtung" sind. Der Filter steht auch in der Adresse der Seite, so führt die Übersicht direkt hierher.',
            viewText: 'Rechts daneben wechselst du zwischen „Kacheln" und „Tabelle". Dein Browser merkt sich die Wahl. Die Tabelle zeigt dieselben Angaben, dazu seit wann eine Wache wartet und wann zuletzt erinnert wurde. Über „Spalten" blendest du weitere ein, zum Beispiel wann die Wache angelegt wurde.',
            tilesTitle: 'So sehen die Kacheln aus',
            tableTitle: 'So sieht die Tabelle aus',
            remindTitle: 'Die Verwaltung erinnern',
            remindText: 'Bei einer Wache, die auf Einrichtung wartet, steht „Erinnerung senden". Kann sich die Verwaltung noch nicht anmelden, bekommt sie einen neuen Link, um ein Passwort zu wählen oder ihre Adresse zu bestätigen. Kann sie sich schon anmelden, bekommt sie eine Mail, dass die Wache noch auf ihre Einrichtung wartet.',
            remindAfterText: 'Darunter steht, wann zuletzt erinnert wurde, und ob von Hand oder automatisch. Nach einer Erinnerung von Hand ist der Knopf zehn Minuten lang gesperrt, damit ein Doppelklick nur eine Mail verschickt. Kann deine Instanz keine Mails senden, gilt eine offene Bestätigung der Adresse stattdessen gleich als erteilt.',
            autoTitle: 'Automatische Erinnerungen',
            autoText: 'Wartet eine Wache auf ihre Verwaltung, erinnert Ember von selbst: einmal nach 7 Tagen und einmal nach 21 Tagen. Danach kommt keine automatische Erinnerung mehr. Die Tage zählen ab dem Moment, an dem die Verwaltung eingetragen wurde, auch bei angenommenen Anträgen und importierten Wachen. Bei Wachen, die schon vor diesem Update gewartet haben, zählen die Tage ab dem Update.',
            autoSkipText: 'Eine automatische Erinnerung fällt aus, wenn in den 24 Stunden davor schon erinnert wurde. Ember schreibt auch nicht an eine Verwaltung ohne eigene Adresse oder an eine Adresse, die die letzte Mail abgewiesen hat. Wartet eine Wache schon länger als 35 Tage, holt Ember die Erinnerung nach 21 Tagen nicht mehr nach.',
            autoResetText: 'Trägst du eine neue Verwaltung ein, beginnt die Wartezeit von vorn, und mit ihr beide Erinnerungen. Eine Erinnerung von Hand verschiebt die automatischen nicht.',
            movedText: 'Ist eine Wache auf eine andere Instanz umgezogen, bleibt hier eine Kopie zurück. Diese Kopie wartet auf niemanden: Sie wird nie erinnert und zählt nicht zu den wartenden Wachen.',
            createTitle: 'Wache erstellen',
            createText: 'Klicke auf Neue Wache und gib einen Namen ein. Nach dem Erstellen kannst du einen Manager zuweisen - die Person, die die Wache verwaltet. In der Tabellenansicht stehen „Neue Wache" und „Wache importieren" als Knöpfe über der Tabelle.',
            editTitle: 'Wache bearbeiten',
            editText: 'Auf der Bearbeitungsseite kannst du den Namen der Wache ändern und den Manager wechseln. Wenn die Manager-E-Mail noch kein Konto hat, wird automatisch eine Einladung versendet.',
            importTitle: 'Wache importieren',
            importText: 'Du kannst eine Wache von einer anderen Ember-Instanz importieren. Klicke auf „Wache importieren" und gib den Transfer-Code ein, den der Manager der Quell-Wache erstellt hat. Die Adresse der Quelle steckt schon im Code.',
            deleteTitle: 'Wache löschen',
            deleteText: 'Wenn du eine Wache löschst, werden alle zugehörigen Daten (Mitglieder, Termine, Inventar usw.) unwiderruflich gelöscht.',
            tip: 'Sei vorsichtig beim Löschen - es gibt kein Zurück.',
        },
        adminSystemNews: {
            title: 'Systemmeldungen',
            subtitle: 'Etwas allen Wachen auf einmal sagen',
            whatIs: 'Was eine Systemmeldung ist',
            whatIsText: 'Eine Systemmeldung wird einmal geschrieben und in jeder Wache gelesen. Sie steht dort in der normalen Neuigkeitenliste, zwischen dem, was die Wache selbst geschrieben hat. Es gibt sie nur einmal: eine Korrektur gilt überall, ein Zurückziehen entfernt sie überall.',
            authorText: 'Als Absender steht Ember daneben, mit einem Abzeichen „System“. Die Instanz ist in keiner Wache Mitglied, deshalb gibt es kein Profil und kein Bild dazu.',
            audienceTitle: 'Für wen sie sichtbar ist',
            audienceText: 'Ohne Auswahl liest sie jeder. Mit Auswahl liest sie nur, wer einen der gewählten Mitgliedstypen hat. Gruppen, Tags und einzelne Mitglieder gibt es nur innerhalb einer Wache, die Meldung steht aber in allen, deshalb werden sie hier nicht angeboten.',
            notifyTitle: 'Benachrichtigen',
            notifyText: 'Ohne Häkchen finden die Mitglieder die Meldung beim nächsten Blick in die Neuigkeiten. Mit Häkchen bekommt jedes Mitglied jeder Wache eine Benachrichtigung, so wie bei einer Neuigkeit der eigenen Wache.',
            notifyTip: 'Sparsam einsetzen. Wer für jede Wartungsankündigung geweckt wird, übersieht irgendwann die Meldung, auf die es ankommt.',
            commentsTitle: 'Kommentare',
            commentsText: 'Unter einer Systemmeldung kann jeder kommentieren. Eine Wache sieht dabei nur die Kommentare aus der eigenen Wache. Hier in der Verwaltung sind alle zu sehen, mit der Wache, aus der sie kommen: eine Frage unter einer Meldung ist an die Instanz gerichtet, und sie lässt sich nur beantworten, wenn man sie liest.',
            correctTitle: 'Korrigieren und zurückziehen',
            correctText: 'Eine Meldung lässt sich nachträglich ändern. Eine Korrektur benachrichtigt nicht noch einmal.',
            retractText: 'Beim Zurückziehen verschwindet die Meldung aus allen Wachen, zusammen mit den Kommentaren darunter.',
        },
        adminApplications: {
            title: 'Wachanträge',
            subtitle: 'Anträge auf Erstellung neuer Wachen prüfen.',
            whatIs: 'Was sind Wachanträge?',
            whatIsText: 'Personen können über das öffentliche Formular die Erstellung einer neuen Wache beantragen. Hier siehst du diese Anträge und kannst sie bearbeiten.',
            processTitle: 'Antrag bearbeiten',
            accept: 'Annehmen - Die Wache wird erstellt und die Person wird als Manager eingesetzt.',
            deny: 'Ablehnen - Der Antrag wird abgelehnt. Du kannst eine Begründung angeben.',
            tabsTitle: 'Tabs',
            tabsText: 'Über die Tabs oben kannst du zwischen ausstehenden und allen Anträgen wechseln.',
            denyModalTitle: 'Ablehnen mit Begründung',
            denyModalText: 'Beim Ablehnen öffnet sich ein Fenster. Dort kannst du eine Begründung eingeben, die dem Antragsteller angezeigt wird.',
            exampleTitle: 'So sieht die Seite aus',
            tip: 'Der Antragsteller muss seine E-Mail-Adresse bestätigen, bevor du den Antrag bearbeiten kannst.',
        },
        adminStationImport: {
            title: 'Wache importieren',
            subtitle: 'Eine Wache von einer anderen Ember-Instanz übernehmen.',
            whatIs: 'Was ist das?',
            whatIsText: 'Diese Seite zeigt den Fortschritt eines laufenden Imports. Tabellen, das Speicher-Backend, Dateien und Avatare werden nacheinander abgearbeitet.',
            phasesTitle: 'Ablauf',
            phasesText: 'Zuerst werden alle Tabellen in topologischer Reihenfolge übernommen, dann wird das Speicher-Backend abgeglichen und schließlich werden Dateien und Avatare kopiert.',
            failureTitle: 'Was passiert bei einem Fehler?',
            failureText: 'Schlägt der Import fehl, wird die Zielwache nicht automatisch gelöscht. Sende den Transfer-Code erneut oder lösche die Wache manuell und beginne neu.',
        },
        adminStationEdit: {
            title: 'Wache bearbeiten',
            subtitle: 'Eine einzelne Wache konfigurieren.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Auf dieser Seite bearbeitest du die Einstellungen einer einzelnen Wache. Du kannst den Namen ändern und den Manager wechseln.',
            createModeTitle: 'Erstellen vs. Bearbeiten',
            createModeText: 'Diese Seite hat zwei Modi: Beim Erstellen gibst du einen Namen und optional eine Manager-E-Mail ein. Beim Bearbeiten siehst du den aktuellen Manager und kannst ihn wechseln.',
            nameTitle: 'Name ändern',
            nameText: 'Ändere den Namen der Wache. Der Name wird überall auf der Plattform angezeigt.',
            managerTitle: 'Manager zuweisen',
            managerText: 'Der Manager ist die Person, die die Wache verwaltet. Gib die E-Mail-Adresse ein - wenn noch kein Konto existiert, wird automatisch eine Einladung versendet.',
            accountStateText: '„Konto aktiv" heißt, der Manager kann sich anmelden. „Einrichtung ausstehend" heißt, er hat noch kein Passwort gewählt oder seine Adresse noch nicht bestätigt.',
            exampleTitle: 'So sieht die Seite aus',
            reminderTitle: 'An die Einrichtung erinnern',
            reminderText: 'Wartet die Wache noch auf ihren Manager, steht im Kasten des Managers ihr Stand: „Wartet auf Verwaltung" oder „In Einrichtung". Darunter findest du „Erinnerung senden", genau wie in der Wachenliste.',
            reminderMailText: 'Kann sich der Manager noch nicht anmelden, bekommt er einen neuen Link. Kann er sich anmelden, erinnert ihn die Mail daran, die Einrichtung abzuschließen. Darunter steht, wann zuletzt erinnert wurde, von Hand oder automatisch nach 7 und 21 Tagen.',
            instanceMailTitle: 'Mailanbieter der Instanz',
            instanceMailText: 'Im Kasten „Mailanbieter der Instanz" gibst du der Wache die Anbieter der Instanz frei. Dann verschickt die Instanz ihre Mails mit, sobald die eigenen Anbieter der Wache für den Tag nichts mehr übrig haben. Eine feste Höchstzahl an Mails pro Tag nur für diese Wache ist möglich. Leer gilt nur der Anteil aller Wachen in Prozent.',
            tip: 'Wenn du den Manager wechselst, erhält die neue Person alle Verwaltungsrechte für die Wache.',
        },
        membersDetail: {
            title: 'Mitglied - Detailansicht',
            subtitle: 'Alle Informationen zu einem einzelnen Mitglied.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du alle Informationen zu einem einzelnen Mitglied auf einen Blick. Die Seite ist in mehrere Tabs aufgeteilt.',
            headerTitle: 'Kopfbereich',
            profileExampleTitle: 'So sieht der Profil-Tab aus',
            permissionsTitle: 'Berechtigungen',
            permissionsText: 'Im Berechtigungen-Tab siehst du den Mitgliedstyp, individuelle Berechtigungen, Gruppen und Tags.',
            permissionsExampleTitle: 'So sieht der Berechtigungen-Tab aus',
            absencesTitle: 'Abwesenheiten',
            absencesText: 'Im Abwesenheiten-Tab siehst du die eingetragenen Abwesenheiten des Mitglieds.',
            inventoryExampleTitle: 'So sieht der Inventar-Tab aus',
            inventoryExampleText: 'Die Gegenstände stehen nach Inventar geordnet. An jedem Gegenstand kannst du einen Tausch starten, ihn einem anderen Mitglied geben oder die Zuweisung aufheben.',
            returnEverythingText: 'Wer das Inventar verwaltet, sieht darüber „Alles zurückfordern". Damit wird für jeden Gegenstand des Mitglieds eine Rückgabe gestartet, zum Beispiel wenn es die Wehr verlässt.',
            movementsText: 'Unter der Liste stehen die Vorgänge des Mitglieds: Ausgaben, Rückgaben und Tausche, die noch laufen.',
            fieldsTitle: 'Profilfelder',
            fieldsText: 'Alle ausgefüllten Profilfelder des Mitglieds werden hier angezeigt.',
            managersTitle: 'Verwalter',
            managersText: 'Bei regulären Mitgliedern siehst du die zugewiesenen Erziehungsberechtigten. Du kannst bestehende Verwalter zuweisen oder neue erstellen. Bei jemandem, der selbst Mitglieder betreut, heißt der Tab „Verwaltete Mitglieder" und listet diese Mitglieder auf; ein Klick öffnet deren Seite.',
            inventoryTitle: 'Inventar',
            inventoryText: 'Alles zur Ausrüstung des Mitglieds an einer Stelle: was fehlt, was es hat und welche Vorgänge gerade laufen. Der Tab ist sichtbar, wenn das Inventar-Modul an ist und du das Inventar sehen darfst. Wer nur das Inventar sehen darf, bekommt die Seite mit diesem einen Tab. Über die Adresse mit #inventory am Ende öffnet sich die Seite direkt hier, so führen auch alle Namen im Inventar hierher.',
            lossesText: 'Unter „Ersetzte Verluste“ steht, was das Mitglied verloren oder beschädigt hat und wofür es Ersatz gab: das Stück, seit wann es fehlte oder beschädigt war, wann es ersetzt wurde und die Notiz dazu. Der Abschnitt erscheint, sobald es etwas zu zeigen gibt.',
            scanTitle: 'Gegenstände per Scan ausgeben',
            scanText: 'Scanne den Code eines Gegenstands oder tippe ihn ein, und er wird dem Mitglied zugewiesen. Mit „Ausgabe planen" wird er nur vorgemerkt und erst später übergeben. Ist der Code noch unbekannt, kannst du den Gegenstand gleich anlegen und ausgeben.',
            missingTitle: 'Fehlende Ausstattung',
            missingText: 'Was für das Mitglied vorgesehen, aber noch nicht zugewiesen ist, steht als Karte „Fehlt“ direkt bei den anderen Gegenständen seines Inventars. Neben dem Namen des Inventars steht, wie viele es hat, wie viele es haben soll und wie viele fehlen. Das sind dieselben Vorgaben, mit denen auch die Überprüfung arbeitet: was die Rolle und die Gruppen des Mitglieds verlangen. Ein verlorener Gegenstand zählt dabei nicht mit, auch wenn er noch beim Mitglied steht, sodass für ihn eine Karte „Fehlt“ erscheint.',
            incomingText: 'Bringt ein laufender Vorgang dem Mitglied etwas, steht dafür eine Karte „Kommt“ im passenden Inventar. Darauf steht das vorgesehene Teil oder, solange noch keins feststeht, das Inventar und die Größe. Darunter steht, welcher Schritt als Nächstes kommt, und der Link führt zum Vorgang. Die Karte füllt eine Lücke, deshalb zeigt dieses Inventar eine fehlende Karte weniger. Bei einem Tausch gilt das erst, wenn das alte Teil abgegeben ist. Du siehst die Karten, wenn du die Vorgänge sehen darfst.',
            missingHandOutText: '„Zuweisen“ auf einer fehlenden Karte öffnet ein Fenster für genau dieses Inventar. Hat es Größen, wählst du zuerst die Größe, dann stehen die passenden Gegenstände aus dem Lager oben in der Suche. Liegt nichts Passendes im Lager, legst du mit „Neu anlegen und zuweisen“ einen neuen Gegenstand an. Sobald die Vorgabe erfüllt ist, verschwindet die Karte.',
            missingProcureText: 'Gibt es den Gegenstand noch gar nicht, bestellst du ihn mit „Beschaffen“. Inventar und Mitglied sind schon ausgefüllt. Die Karte zeigt danach „Beschaffung geplant“ oder „Beschaffung bestellt“, ein Klick darauf öffnet die Beschaffung. Das geht nur bei Inventaren gleicher Stücke und wenn eure Wache die Beschaffung nutzt.',
            financeTitle: 'Finanzen',
            financeText: 'Führst du bei einem Konto oder Topf die Bücher oder sortierst die Erstattungen, hat die Seite den Tab Finanzen. '
                + 'Er zeigt die offenen und bezahlten Posten, die Erstattungen, die ausgestellten Belege und die letzten Buchungen '
                + 'des Mitglieds, jeweils nur auf den Konten und Töpfen, die du siehst.',
            changesTitle: 'Änderungsverlauf',
            changesText: 'Zeigt alle Profiländerungen dieses Mitglieds. Du kannst Änderungen bestätigen und optional einen Kommentar hinterlassen.',
            formerTitle: 'Als ehemalig markieren',
            formerText: 'Über den Button kannst du das Mitglied als ehemalig markieren. Voraussetzung: Alle zugewiesenen Gegenstände müssen zurückgegeben sein. '
                + 'Was in den Finanzen noch offen ist, steht im Dialog als Hinweis und hält das Ausscheiden nicht auf.',
            linkTitle: 'Kontoverknüpfung',
            linkText: 'Gab es zur eingeladenen Adresse schon ein Konto, wird die Person erst gefragt. Bis sie zustimmt, hat das Mitglied kein Konto. Oben auf der Seite steht dann, ob die Anfrage wartet, abgelehnt wurde oder abgelaufen ist.',
            linkSendAgainText: 'Eine wartende oder abgelaufene Anfrage kannst du erneut senden, frühestens einen Tag nach dem letzten Mal. Hat die Person abgelehnt, lade lieber eine andere Adresse ein.',
            tip: 'Klicke auf „Bearbeiten", um die Rollen und Profilfelder des Mitglieds zu ändern.',
        },
        membersEdit: {
            title: 'Mitglied bearbeiten',
            subtitle: 'Rollen, Profilfelder und Notizen eines Mitglieds verwalten.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Hier bearbeitest du die Daten eines einzelnen Mitglieds. Die Ansicht ist in vier Tabs aufgeteilt.',
            exampleTitle: 'So sieht die Seite aus',
            permissionsTitle: 'Berechtigungen',
            permissionsText: 'Im Berechtigungen-Tab änderst du den Mitgliedstyp, individuelle Berechtigungen, Gruppen und Tags. Berechtigungen, die schon durch den Mitgliedstyp oder eine Gruppe gewährt sind, erscheinen aktiviert und gesperrt - darunter steht, woher sie kommen. Eine eingerückte Berechtigung ist in der darüber enthalten, und „Auch enthalten in“ zeigt, welche Berechtigungen sie außerdem mitbringen. Wer Stationsadministrator ist, hat automatisch alle anderen Berechtigungen.',
            permissionsExampleTitle: 'So sieht der Berechtigungen-Tab aus',
            groupsTitle: 'Gruppen und Tags',
            groupsText: 'Gruppen und Tags stehen oben im Tab. Ein Klick auf eine Gruppe nimmt das Mitglied auf '
                + 'oder heraus, gespeichert wird sofort.',
            groupSetText: 'Gruppen eines Gruppensets stehen zusammen unter dem Namen des Sets. Das Mitglied kann '
                + 'nur in einer davon sein: Wählst du eine andere, wird es verschoben, mit „Keine" verlässt es das Set.',
            groupBoundText: 'Eine Gruppe nur für andere Mitgliedstypen ist ausgegraut. Darunter steht, für welche '
                + 'Mitgliedstypen sie gedacht ist.',
            groupRuleText: 'Gruppen und Tags mit einem Zauberstab bekommen ihre Mitglieder aus einer Regel. Sie '
                + 'zeigen, ob das Mitglied dabei ist, lassen sich hier aber nicht umschalten.',
            typeChangeText: 'Änderst du den Mitgliedstyp und passt das Mitglied danach nicht mehr in eine seiner '
                + 'Gruppen, zeigt Ember dir diese Gruppen vorher. Bestätigst du, wird es aus ihnen genommen.',
            relationsTitle: 'Beziehungen',
            relationsText: 'Im Beziehungen-Tab siehst du, welche Erziehungsberechtigte dem Mitglied zugeordnet sind. Du kannst bestehende zuweisen oder neue erstellen.',
            guardianOrderText: 'Haben mehrere Erziehungsberechtigte ein Mitglied, legst du mit den Pfeilen oder per Ziehen fest, '
                + 'wer zuerst steht. Die erste Person ist in Dokumenten „Erziehungsberechtigte 1", die zweite '
                + '„Erziehungsberechtigte 2". Ember merkt sich auch, wann und von wem eine Zuordnung angelegt wurde.',
            relationsExampleTitle: 'So sieht der Beziehungen-Tab aus',
            formerTitle: 'Als ehemalig markieren',
            formerText: 'Auf der Detailseite kannst du ein Mitglied als ehemalig markieren. Alle zugewiesenen Gegenstände müssen vorher zurückgegeben sein. '
                + 'Was in den Finanzen noch offen ist, steht im Dialog als Hinweis und hält das Ausscheiden nicht auf.',
            accountTitle: 'Profil - Kontodaten',
            accountText: 'Im Profil-Tab kannst du Vorname, Nachname, E-Mail-Adresse und die Profilfelder bearbeiten. Klicke auf „Speichern", um die Änderungen zu übernehmen.',
            usernameText: 'Darunter steht der Benutzername. Damit meldet sich das Mitglied statt mit seiner '
                + 'E-Mail-Adresse an, beides führt zum selben Konto. Lässt du das Feld leer, meldet es sich '
                + 'wie bisher mit seiner Adresse an; jeder Name kann nur einmal vergeben werden.',
            fieldsTitle: 'Profil - Profilfelder',
            fieldsText: 'Bearbeite die Profilfelder des Mitglieds. Pflichtfelder sind mit einem Stern markiert.',
            notesTitle: 'Notizen',
            notesText: 'Im Notizen-Tab kannst du interne Notizen zum Mitglied hinterlassen. Notizen sind nur für Verwalter sichtbar und haben einen Versionsverlauf.',
            oneTimePasswordTitle: 'Einmalpasswort erstellen',
            oneTimePasswordText: 'Unter den Tabs findest du „Einmalpasswort erstellen". Damit bekommt das Mitglied ein neues Passwort, das Ember auswürfelt. Das hilft, wenn keine Mail mit Link ankommen kann.',
            oneTimePasswordEffects: 'Das alte Passwort funktioniert danach nicht mehr, und alle Sitzungen enden. Ember zeigt dir die Zugangsdaten einmal, zum Kopieren oder Drucken. Beim ersten Anmelden wählt das Mitglied ein eigenes Passwort, das Einmalpasswort gilt sieben Tage.',
            oneTimePasswordAlone: 'Das geht nur für Konten, die allein zu deiner Wache gehören. Ist das Konto auch an einer anderen Wache, hat es eine Rolle in einem Verband oder verwaltet es die Instanz, zeigt Ember dir das an. Dann hilft die Administration der Instanz.',
            tip: 'Berechtigungen bestimmen, was ein Mitglied sehen und tun darf. Sei vorsichtig beim Zuweisen von Verwaltungsrechten.',
        },
        membersImport: {
            title: 'Mitglieder importieren',
            subtitle: 'Viele Mitglieder auf einmal per CSV-Datei anlegen.',
            whatIs: 'Was ist der CSV-Import?',
            whatIsText: 'Mit dem CSV-Import kannst du viele Mitglieder gleichzeitig anlegen, anstatt jedes einzeln einzutragen. Du lädst eine Tabelle hoch und ordnest die Spalten den richtigen Feldern zu.',
            step1: 'Schritt 1: Datei hochladen',
            step1Text: 'Lade eine CSV-Datei hoch (z.B. aus Excel exportiert). Wähle das passende Trennzeichen (Komma, Semikolon oder Tab).',
            step2: 'Schritt 2: Spalten zuordnen',
            step2Text: 'Ordne jede CSV-Spalte einem Zielfeld zu (z.B. „Spalte A" → „Vorname"). Nicht benötigte Spalten auf „Überspringen" setzen. '
                + 'Eine Spalte mit dem Eintrittsdatum ordnest du „Beigetreten am“ zu. Ohne sie gilt der Tag des Imports. '
                + 'Ob Tag, Monat oder Jahr vorne steht, erkennt Ember an allen Daten einer Spalte, egal ob mit Punkten, Bindestrichen oder Schrägstrichen: '
                + '01.04.2019, 1.4.19, 2019-04-01 und 03-16-60 werden alle gelesen. Unter „Datumsformat“ legst du die Reihenfolge selbst fest. Eine zweistellige Jahreszahl liegt nie in der Zukunft, aus 78 wird 1978.',
            mergeTitle: 'Zusammenführen & Aufteilen',
            mergeText: 'Du kannst zwei Spalten zu einem Feld zusammenführen (z.B. Straße + Hausnummer) oder eine Spalte auf mehrere Felder aufteilen (z.B. „Max Mustermann" → Vorname + Nachname).',
            valueMapTitle: 'Werte zuordnen',
            valueMapText: 'Bei Ja/Nein-Feldern, Auswahlfeldern und der Gruppenspalte kannst du die Werte aus der Datei auf die richtigen Zielwerte abbilden (z.B. „m" → „männlich"). Die möglichen Zielwerte stehen zur Auswahl, du musst sie nicht abtippen. Bei Gruppen bekommst du die Gruppen deiner Wache angeboten, damit aus „JF 1" nicht versehentlich eine zweite Gruppe entsteht.',
            previewTitle: 'Schritt 3: Vorschau prüfen',
            previewText: 'Vor dem endgültigen Import siehst du eine Vorschau aller Einträge. Prüfe die Zuordnungen, bevor die Daten importiert werden.',
            skipRowTitle: 'Einzelne Zeilen überspringen',
            skipRowText: 'Jede Zeile der Vorschau lässt sich überspringen und wieder hereinnehmen. Das ist einfacher, als die Datei zu bearbeiten und von vorn anzufangen, wenn eine Zeile zu jemandem gehört, der nicht mehr dabei ist.',
            duplicatesTitle: 'Dieselbe Liste erneut einlesen',
            duplicatesText: 'Wer schon an der Wache ist, wird übersprungen und nicht doppelt angelegt. Erkannt wird das an der E-Mail-Adresse, und wo die Datei keine enthält, am Namen innerhalb deiner Wache. Am Ende steht, wer übersprungen wurde.',
            groupsFitText: 'Nimmt eine Gruppe aus der Datei den Mitgliedstyp nicht auf oder ist das Mitglied schon in '
                + 'einer anderen Gruppe ihres Gruppensets, wird es trotzdem angelegt, aber nicht zugeordnet. Die Zeile '
                + 'steht am Ende in den Hinweisen.',
            step3: 'Schritt 4: Import abschließen',
            step3Text: 'Prüfe die Vorschau und klicke auf „Importieren". Die Mitglieder werden angelegt und erhalten Einladungen.',
            tip: 'Du kannst auch Erziehungsberechtigter (Betreuer/Eltern) direkt mit importieren und zuordnen.',
        },
        membersImportTeam: {
            title: 'Teammitglieder importieren',
            subtitle: 'Teammitglieder per CSV-Datei anlegen.',
            whatIs: 'Was ist der Team-Import?',
            whatIsText: 'Wie der normale Import, aber speziell für Teammitglieder (Betreuer, Trainer). Importierte Personen erhalten automatisch die Team-Rolle.',
            groupsFitText: 'Nimmt eine Gruppe aus der Datei kein Team auf, wird die Person trotzdem angelegt, aber '
                + 'nicht zugeordnet. Die Zeile steht am Ende in den Hinweisen.',
            tip: 'Der Ablauf ist identisch zum normalen Import - nur die Rolle ist anders.',
        },
        newsEdit: {
            title: 'Neuigkeit erstellen / bearbeiten',
            subtitle: 'Eine Nachricht verfassen oder bearbeiten.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Hier schreibst du eine neue Neuigkeit oder bearbeitest eine bestehende.',
            titleField: 'Titel',
            titleFieldText: 'Gib der Neuigkeit einen kurzen, aussagekräftigen Titel.',
            fromEventTitle: 'Aus einem Termin geschrieben',
            fromEventText: 'Steht oben ein blauer Hinweis, kommt der Entwurf aus einem Termin: du hast dort „Als Neuigkeit ankündigen" gewählt. Der Entwurf besteht schon aus Blöcken: ein Terminblock für den Tag, die Beschreibung des Termins und ein Text mit Anmeldeschluss, Plätzen und den Angaben aus der Terminübersicht. Jeden Block kannst du ändern, verschieben oder löschen. War der Termin auf eine Auswahl beschränkt, ist es die Neuigkeit auch.',
            eventBlockTitle: 'Terminblock',
            eventBlockText: 'Ein Terminblock zeigt einen Termin immer mit seinem aktuellen Namen, seiner Zeit und einem Link. In Neuigkeiten und Wiki-Artikeln kannst du auch interne Termine wählen, sofern alle Mitglieder sie sehen dürfen. Termine nur für einen Teil der Wache stehen nicht zur Wahl, auch wenn du selbst sie sehen darfst, denn der Block zeigt allen Lesern dasselbe. Bei wiederkehrenden Terminen legst du fest, welcher Tag gemeint ist. Wer den Termin nicht sehen darf, etwa auf einer Partnerwache oder im öffentlichen Blog, sieht an dieser Stelle nur den Hinweis, dass der Termin nicht verfügbar ist.',
            fromEventWideningText: 'Schaltest du so einen Entwurf zum Blog oder zu Partnerwachen frei, wird der Hinweis rot und zählt auf, welche Angaben des Termins die Neuigkeit mitnimmt und welche davon am Termin selbst nicht öffentlich sind.',
            contentTitle: 'Inhalt',
            contentText: 'Schreibe deinen Text. Du kannst Markdown verwenden: **fett**, *kursiv*, ## Überschriften, - Listen, [Links](url).',
            previewTitle: 'Vorschau',
            previewText: 'Klicke auf „Vorschau", um zu sehen, wie die Neuigkeit für die Mitglieder aussehen wird.',
            visibilityTitle: 'Sichtbarkeit',
            visibilityText: 'Du kannst die Neuigkeit auf bestimmte Gruppen einschränken. Ohne Einschränkung ist sie für alle sichtbar.',
            markdownEditorText: 'Der Inhalt wird mit einem Rich-Text-Editor geschrieben. Du kannst Text fett, kursiv und als Liste formatieren.',
            tagRestrictionsText: 'Neben Gruppen kannst du auch nach Tags einschränken. So erreichst du genau die richtigen Mitglieder.',
            federationTitle: 'Föderation',
            federationText: 'Wenn deine Wache Föderationspartner hat, kannst du Neuigkeiten auch an Partnerwachen teilen. Wähle aus, ob alle oder nur bestimmte Partner die Neuigkeit sehen.',
            attachmentsTitle: 'Anhänge',
            attachmentsText: 'Eine Neuigkeit kann Dateien mitgeben - das Protokoll, das Anmeldeformular, den Flyer. Du wählst sie aus den Medien der Wache, gibst ihnen bei Bedarf einen Anzeigenamen und bringst sie in die Reihenfolge, in der sie unter dem Text stehen sollen.',
            attachmentsTravelText: 'Anhänge gehören zur Neuigkeit, nicht zum Text: sie stehen unter dem Beitrag, reisen im Blog-Feed mit und erscheinen auch bei Partnerwachen. Wer den Link kennt, kann die Datei laden - für wirklich vertrauliche Unterlagen ist ein Anhang deshalb nicht gedacht.',
            blocksTitle: 'Mit dem Seiten-Editor schreiben',
            blocksText: 'Für längere Beiträge kannst du eine Neuigkeit auf den Seiten-Editor umstellen: Zeilen und Spalten, Bilder neben dem Text, Hinweiskästen, Galerien, Code-Blöcke. Dein bisheriger Text wandert dabei in einen einzelnen Textblock und geht nicht verloren.',
            blocksOneWayText: 'Der Weg zurück ist nicht vorgesehen. Der gespeicherte Text einer Block-Neuigkeit wird bei jedem Speichern aus den Blöcken erzeugt - davon leben Suche, Vorschau, Feed und Partnerwachen. Wer wieder einfach schreiben will, legt eine neue Neuigkeit an.',
            tip: 'Mitglieder mit aktivierten E-Mail-Benachrichtigungen werden automatisch informiert.',
        },
        eventEdit: {
            eventGroupPart: 'Gehört ein Termin zu einer Terminreihe, fehlen hier Anmeldung, wer sich anmelden darf, und Teilen mit Partnerwachen. Das legst du bei der Terminreihe fest.',
            partLimitText: 'Unter „Plätze pro Termin“ gibst du einem Termin der Terminreihe eine eigene Zahl an Plätzen, etwa für einen größeren Raum. Bleibt das Feld leer, gilt die Zahl der Terminreihe, die als grauer Text im Feld steht.',
            inheritedSettingsTitle: 'Einstellungen der Terminreihe',
            inheritedSettingsText: 'Gehört ein Termin zu einer Terminreihe, übernimmt er Kategorie, Anwesenheitsvorlage und Erinnerungen von ihr. Sie stehen in einem eigenen Kasten und nicht noch einmal im Formular. Mit "Überschreiben" legst du für diesen Termin etwas anderes fest; erst dann erscheint die Einstellung im Formular, wo du sie ändern kannst. Leerst du die eigene Einstellung wieder, gilt wieder die der Terminreihe.',
            exampleGroupCategory: 'Lehrgang',
            examplePartCategory: 'Prüfung',
            inheritedFilesText: 'Dokumente zum Mitbringen, die die Terminreihe verlangt, stehen hier mit dem Zeichen „Terminreihe“ und lassen sich nicht entfernen. Die Dateien der Terminreihe änderst du bei der Terminreihe, sie stehen auf der Seite des Termins.',
            exampleGroupTemplate: 'Ausbildung',
            saveTitle: 'Speichern und Benachrichtigen',
            saveText: 'Wer einen bestehenden Termin speichert, der noch Termine ab heute hat, bekommt vor dem Speichern eine Abfrage. Abbrechen führt zurück zum Formular, ohne etwas zu speichern.',
            saveScopeText: 'Bei einem wiederkehrenden Termin wird gefragt, wofür die Änderung gilt: nur für diesen Termin, für diesen und alle späteren Termine oder für alle Termine. „Nur dieser Termin“ löst den Tag heraus und macht ihn zu einem eigenen Termin. „Dieser und alle späteren Termine“ beendet den wiederkehrenden Termin vor diesem Tag und führt ihn ab hier als neuen weiter. Anmeldungen, Antworten und Anwesenheitslisten der betroffenen Tage ziehen mit, Kommentare bleiben beim bisherigen Termin.',
            saveNoticeText: 'Danach wird gewählt, ob die Betroffenen benachrichtigt werden. Voreingestellt ist keine Benachrichtigung. Wer benachrichtigt, kann einen Hinweis von bis zu 500 Zeichen mitschicken. Die Nachricht nennt, was sich geändert hat, aber nicht die alten und neuen Inhalte.',
            saveMovedText: 'Ändert sich die Anfangszeit eines Termins, für den sich jemand angemeldet hat, erfahren die Angemeldeten die neue Zeit in jedem Fall. Die Abfrage zeigt das an, und wer zusätzlich benachrichtigt wird, bekommt nur eine Nachricht.',
            saveTip: 'Der Termin, von dem aus der Editor geöffnet wurde, ist in der Abfrage schon ausgewählt. Vergangene Termine lassen sich nicht auswählen, sie bleiben, wie sie waren.',
            fromAttendanceTitle: 'Felder aus der Anwesenheitsvorlage',
            fromAttendanceText: 'Hast du eine Anwesenheitsvorlage gewählt, kannst du deren Felder direkt übernehmen - einzeln oder alle auf einmal. Sie kommen mit Namen, Typ und Einstellungen an und sind gleich mit dem Feld auf dem Bogen verknüpft, sodass die Antwort vom Termin später dort landet. Ein schon übernommenes Feld wird nicht noch einmal angeboten.',
            registrationFieldsTitle: 'Fragen bei der Anmeldung',
            registrationFieldsText: 'Bei Terminen mit Anmeldung kannst du zusätzliche Angaben abfragen - zum Beispiel die Shirtgröße, die Anzahl der Begleitpersonen oder was jemand mitbringt. Jede Frage hat einen Antworttyp und kann Pflicht sein.',
            registrationFieldsDefaults: 'Ein Vorgabewert wird beim Öffnen des Anmeldeformulars vorausgefüllt und kann geändert werden. Er zählt erst als Antwort, wenn die Anmeldung abgeschickt wird.',
            registrationFieldsOverview: 'Mit „In der Anmeldeliste anzeigen" entscheidest du, ob die Antwort direkt neben dem Namen in der Anmeldeliste steht oder nur an der Anmeldung selbst.',
            registrationFieldsDescription: 'Unter „Erklärung" kannst du in einem Satz sagen, was mit der Frage gemeint ist. Er steht beim Anmelden unter der Frage, in der Anmeldeliste und in Exporten bleibt es beim Namen der Frage.',
            attachmentsTitle: 'Dateien zum Termin',
            attachmentsText: 'Ein Termin kann Dateien mitgeben: den Laufzettel, das Formular zum Mitbringen, den Plan für den Termin. Du wählst sie aus den Medien der Wache oder lädst sie dort hoch, gibst ihnen bei Bedarf einen Anzeigenamen und bringst sie in die Reihenfolge, in der sie auf der Terminseite stehen sollen.',
            attachmentsSavedText: 'Änderungen an den Dateien gelten sofort, nicht erst mit dem Speichern des Termins. Bei einem neuen Termin werden die Dateien angehängt, sobald du ihn speicherst, nach den Dateien einer Vorlage.',
            attachmentsInternalText: 'Mit dem Schalter „Intern" legst du fest, wer eine Datei bekommt. Ohne ihn sieht sie jeder, der den Termin sehen darf, Partnerwachen eingeschlossen. Mit ihm bleibt sie bei den Leuten, die den Termin durchführen: Wer Termine bearbeiten darf oder das Recht auf interne Termindaten hat, sieht sie, sonst niemand, und an Partnerwachen wird sie nicht weitergegeben.',
            attachmentsFilesText: 'Dateien liegen weiterhin in den Medien der Wache. Ein angehängtes Bild oder Dokument lässt sich dort nicht löschen, solange ein Termin es mitgibt, und derselbe Laufzettel kann an mehreren Terminen hängen, ohne mehrfach zu belegen.',
            documentsTitle: 'Mitzubringende Dokumente',
            documentsText: 'Unter „Mitzubringende Dokumente" öffnet „Dokument hinzufügen" die Auswahl der Dokumentvorlagen, die als „Für Termine" markiert sind, etwa eine Einverständniserklärung. Dort suchst du, siehst die erste Seite jeder Vorlage und übernimmst mehrere auf einmal. Jede angemeldete Person oder ihre Erziehungsberechtigten laden auf der Terminseite ein Exemplar herunter, ausgefüllt mit ihren Daten und denen des Termins.',
            documentsSigningText: 'Ist das Modul Dokumente aktiv, lassen sich die Dokumente auch direkt in der App unterschreiben.',
            documentsTemplateText: 'Wird der Termin aus einer Termin-Vorlage erstellt, kommen deren Dokumente mit. Eine archivierte Vorlage bleibt in der Liste, bis du sie entfernst, lässt sich aber nicht neu hinzufügen.',
            documentsPartnersText: 'Teilt die Wache den Termin mit Partnerwachen, unterschreiben deren Mitglieder ein Dokument mit Unterschriftsfeldern bei ihrer eigenen Wache, und alle dasselbe Exemplar je Termintag. Deshalb darf ein solches Dokument nur den Termin, die Wache und das heutige Datum nennen, keine Person, keine Blöcke nur für manche enthalten und nur die teilnehmende Person, die erste oder eine beliebige erziehungsberechtigte Person unterschreiben lassen. Das wird geprüft, wenn die Dokumente eines geteilten Termins gesetzt werden und wenn ein Termin mit solchen Dokumenten geteilt wird.',
            title: 'Termin erstellen / bearbeiten',
            subtitle: 'Einen Termin einrichten oder ändern.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Hier erstellst du einen neuen Termin oder bearbeitest einen bestehenden. Alles steht in einem Formular, in der Reihenfolge, in der du es ausfüllst, und gespeichert wird ganz unten. Erklärungen stecken hinter dem Info-Symbol neben einer Einstellung.',
            sectionsText: 'Offen stehen nur Name, Zeit, Kategorie, Beschreibung und die Anmeldung mit Plätzen und Anmeldeschluss. Alles andere steht in eingeklappten Abschnitten: Mindestanzahl, Felder und Anwesenheitsliste, Erinnerungen, wer sich anmelden darf und wer den Termin sehen darf, Fragen zur Anmeldung, Dokumente und Dateien sowie Partnerwachen. Neben jedem Abschnitt steht in einer Zeile, was darin eingestellt ist, etwa „Fragen: 3“ oder „nicht festgelegt“. Ein Klick auf die Überschrift öffnet ihn. Muss dir etwas auffallen, etwa eine Freigabe der Vorlage, die nicht übernommen wurde, öffnet er sich von selbst.',
            generalTitle: 'Name, Zeit und Wiederholung',
            generalText: 'Oben stehen der Name sowie Beginn und Ende, jeweils mit Datum und Uhrzeit in eigenen Feldern. Mit „Wiederkehrend“ wird daraus ein wiederkehrender Termin: daneben wählst du den Rhythmus und den Wochentag.',
            generalFollowText: 'Verschiebst du den Beginn, wandert das Ende mit, sodass der Termin gleich lang bleibt. Der Wochentag folgt dem Datum des Beginns, bis du selbst einen anderen wählst.',
            repeatEndTitle: 'Wann die Wiederholung endet',
            repeatEndText: 'Ein wiederkehrender Termin läuft standardmäßig ohne Ende. Du kannst stattdessen ein Datum angeben, bis zu dem er stattfindet, oder eine Anzahl, wie oft er insgesamt stattfindet, gezählt ab dem ersten Termin. Nach dem letzten Termin verschwindet er aus Kalender, Erinnerungen und Kalender-Abo, ohne dass jemand ihn löschen muss.',
            templateTitle: 'Anwesenheitsvorlage',
            templateText: 'Verknüpfe optional eine Anwesenheitsvorlage. Damit kannst du die Anwesenheit direkt aus dem Termin starten.',
            registrationTitle: 'Anmeldung',
            registrationText: 'Aktiviere „Anmeldung erforderlich", wenn sich Mitglieder vorher anmelden sollen. Du kannst einen Anmeldeschluss setzen, die Plätze begrenzen und eine Mindestanzahl festlegen. Die Fragen zur Anmeldung stehen immer im Formular; fügst du eine hinzu, schaltet sich die Anmeldung ein und bleibt an, solange es Fragen gibt.',
            deadlineTitle: 'Anmeldeschluss',
            deadlineText: 'Der Anmeldeschluss ist ein fester Zeitpunkt oder eine Zeitspanne vor Beginn, auf die Minute genau oder um Mitternacht. „7 Tage vorher, um Mitternacht“ schließt die Anmeldung für einen Termin am Samstag um 10 Uhr am Samstag davor um 0 Uhr. Bei wiederkehrenden Terminen gilt eine Zeitspanne für jeden Termin einzeln, ein fester Zeitpunkt schließt alle Termine auf einmal.',
            deadlineAfterText: 'Nach dem Anmeldeschluss können sich Mitglieder nicht mehr selbst anmelden. Offene Anmeldungen bleiben zur Entscheidung, und die Verwalter bekommen je Termin einen Hinweis. Wer den Termin verwaltet, kann weiterhin jemanden anmelden.',
            queueTitle: 'Nachrückliste',
            queueText: 'Sind alle Plätze belegt, kommen weitere Anmeldungen auf die Nachrückliste. Wird ein Platz frei, rückt die erste Person von selbst nach und bekommt Bescheid. Das geht bis zum Beginn des Termins.',
            queueOrderText: 'Unter den Plätzen wählst du die Reihenfolge der Nachrückliste: nach Anmeldezeit, also wer zuerst kommt, oder nach Fairness-Punkten. Dann rückt zuerst nach, wer zuletzt oft abgelehnt wurde.',
            minimumTitle: 'Mindestanzahl',
            minimumText: 'Mit einer Mindestanzahl legst du fest, wie viele Zusagen ein Termin braucht. Darunter trägst du ein, wie viele Tage vor jedem Termin sie erreicht sein muss. Geprüft wird ab Mitternacht dieses Tages. Sind es dann zu wenige, wird genau dieser eine Termin automatisch abgesagt und alle Angemeldeten werden benachrichtigt.',
            minimumSeriesText: 'Bei einem wiederkehrenden Termin zählt jeder Termin für sich. Ein schwach besuchter Termin fällt aus, die anderen Termine bleiben bestehen.',
            remindersTitle: 'Erinnerungen',
            remindersText: 'Du kannst Erinnerungen einrichten, die Mitglieder eine bestimmte Anzahl Tage vor dem Termin benachrichtigen.',
            restrictionsTitle: 'Wer sich anmelden darf und wer den Termin sehen darf',
            restrictionsText: 'Ein Termin trägt zwei Angaben, und sie beantworten verschiedene Fragen. Bei „Wer sich anmelden darf" legst du fest, für wen der Termin ist. Alle anderen sehen ihn weiterhin im Kalender und können ihn nur nicht beantworten.',
            restrictionsButtonsText: 'Ohne Angabe steht der Termin allen offen. Eine Angabe fügst du mit ihrem Knopf hinzu, „Entfernen“ öffnet den Termin wieder für alle.',
            restrictionsVisibilityText: 'Bei „Wer den Termin sehen darf" legst du fest, wer überhaupt von dem Termin erfahren darf. Für alle anderen existiert er nirgends: nicht im Kalender, nicht in der Suche, nicht im abonnierten Kalender und in keiner Benachrichtigung. Ohne Auswahl sehen ihn alle.',
            restrictionsLockText: 'Das Schloss in den Listen steht für die Sichtbarkeit. Ein Termin, für den du dich nur nicht anmelden kannst, trägt keins.',
            restrictionsOutsideText: 'Ein Termin mit eingeschränkter Sichtbarkeit kann weder öffentlich auf der Webseite der Wache stehen noch mit Partnerwachen geteilt werden. Anmelden kann sich ohnehin nur, wer den Termin sieht.',
            federationTitle: 'Föderation',
            federationText: 'Wenn deine Wache Föderationspartner hat, kannst du den Termin für andere Wachen freigeben.',
            federationPlacesText: 'Unter „Plätze für Partnerwachen“ kannst du einer Partnerwache die Entscheidung über die Anmeldungen ihrer Mitglieder überlassen, auf Wunsch mit einer festen Zahl an Plätzen je Termin. Teilst du den Termin nicht mehr mit dieser Wache, fällt die Vereinbarung weg.',
            fieldDefaultsTitle: 'Feld-Vorbelegung',
            fieldDefaultsText: 'Wenn eine Anwesenheitsvorlage verknüpft ist, kannst du Felder mit festen Werten vorbelegen.',
            fieldsTitle: 'Eigene Felder',
            fieldsText: 'Eigene Felder kannst du für viele Datenarten anlegen - Text, Zahl, Datum, Ort, Auswahl, sowie Mitglieder. Mitgliederfelder können auf eine Gruppe, einen Benutzertyp oder ein Tag eingeschränkt werden.',
            fieldsLineText: 'Jedes Feld steht in einer Zeile mit Name, Wert und Typ. Das Auge zeigt das Feld in der Übersicht, die Weltkugel macht es öffentlich, und die Kette zeigt, dass es ein Feld der Anwesenheit ausfüllt. Der Pfeil neben dem Papierkorb öffnet die übrigen Einstellungen.',
            placeTitle: 'Orte auf der Karte',
            placeText: '„Ort“ und „Treffpunkt“ legen Ortsfelder an. Steht in einem Ortsfeld ein Text, öffnet „Auf der Karte“ eine Karte dazu. Gibt es für den Text noch keine Markierung und hat die Instanz eine Adresssuche, sucht die Karte ihn in der Nähe der Wache; sonst setzt du die Markierung mit einem Klick. Gespeichert wird die Markierung für den Text, so dass jeder Termin mit demselben Ort sie zeigt. Der Text im Feld bleibt dabei, wie er ist. Eine falsch gesetzte Markierung nimmt „Markierung entfernen“ wieder weg. Termine und Vorlagen, die ihren Ort schon vor den Ortsfeldern in einem Textfeld hatten, bekommen keine Karte. Soll dort eine Karte erscheinen, lege den Ort einmal als Ortsfeld neu an. Bei einer Terminreihe gibt es „Auf der Karte“ ebenso, die Karte selbst steht aber bei ihren einzelnen Terminen und nicht auf der Seite der Terminreihe. '
                + 'Unter den weiteren Einstellungen eines Ortsfelds steht „Ort im Kalender“. Ein Ortsfeld mit diesem Haken ist der Ort, den Kalenderabos und Einladungen von der Nachrückliste zeigen. „Treffpunkt“ hat den Haken schon. '
                + 'Ohne Haken zeigt der Kalender den ersten ausgefüllten Ort. Die übrigen Orte stehen in der Beschreibung des Eintrags. Nur ein Ortsfeld eines Termins, einer Vorlage oder einer Terminreihe kann den Haken haben; setzt du ihn bei einem anderen, verliert ihn das bisherige.',
            selfRegistrationTitle: 'Selbsteintragung für Mitgliederfelder',
            selfRegistrationText: 'Wenn du „Selbsteintragung erlauben" für ein Mitgliederfeld aktivierst, können sich passende Mitglieder selbst eintragen - auch ohne die Berechtigung zum Bearbeiten des Termins. Ist das Feld auf eine Gruppe, einen Mitgliedstyp oder einen Tag beschränkt, sehen nur Mitglieder darin den Knopf „Eintragen". Nach dem Anmeldeschluss steht dort „Eintragung geschlossen", wer schon eingetragen ist, kann sich aber weiter austragen. Bei Einzelfeldern bleibt der Platz beim ersten Mitglied, das ihn nimmt; nur diese Person kann den Platz wieder freigeben. Listenfelder erlauben mehrere Eintragungen.',
            loadTemplateTitle: 'Vorlage laden',
            loadTemplateText: 'Über den Button „Vorlage laden" oben rechts werden alle gespeicherten Einstellungen einer Vorlage in den Termin übernommen. Was die Vorlage leer lässt, bleibt im Formular so, wie es ist.',
            loadTemplateRulesText: 'Auch die Anmelderegeln kommen mit: Mindestanzahl und Anmeldeschluss. Der Anmeldeschluss steht in der Vorlage als Zeitspanne vor dem Beginn und gilt so für den Termin, bei wiederkehrenden Terminen für jeden Termin einzeln. Eine Vorlage ohne Anmeldeschluss lässt den eingetragenen stehen.',
            loadTemplateShareText: 'Feld-Vorbelegungen und die Freigabe für Partnerwachen kommen ebenfalls mit. Die Freigabe übernimmt das Formular nur, wenn du Termine föderieren darfst, und nur für Partnerwachen, mit denen deine Wache gerade aktiv verbunden ist. Sonst steht ein Hinweis beim Schalter „Mit Partnerwachen teilen“ am Ende des Formulars.',
            loadTemplateFilesText: 'Die Dateien der Vorlage hängen an einem neuen Termin, sobald du ihn speicherst. Bis dahin zeigt das Formular, welche Dateien das sind. Wendest du die Vorlage auf einen schon gespeicherten Termin an, werden ihre Dateien sofort angehängt.',
            copyTitle: 'Einen Termin kopieren',
            copyText: 'Über „Kopieren" auf der Terminseite oder in der Terminliste öffnet sich dieses Formular mit allem, was der kopierte Termin einstellt: Felder, Fragen, wer den Termin sieht und wer sich anmelden darf, Anmeldung, Erinnerungen, Freigabe und mitzubringende Dokumente. Ein Hinweis oben nennt das Original und führt zu ihm zurück. Dateien und Materialbedarf kommen beim Speichern mit. Anmeldungen, Antworten, Anwesenheit, Kommentare und Notizen bleiben beim Original, ebenso Werte von Feldern, die Personen nennen.',
            copyDatesText: 'Ein einmaliger Termin startet ohne Datum, damit die Kopie nicht aus Versehen auf dem Tag des Originals landet. Gib zuerst den Beginn ein, das Ende folgt mit der Dauer des Originals. Eine Terminreihe behält Wiederholung, Uhrzeiten und Ende und beginnt am nächsten passenden Tag ab heute. Ein Ende, das schon vorbei ist, entfällt; trag dann ein neues ein. Ein Anmeldeschluss als Zeitspanne vor Beginn kommt mit. Ein fester Zeitpunkt gehört zu den Terminen des Originals und entfällt.',
            tip: 'Wiederkehrende Termine werden automatisch während Pausen/Ferien ausgeblendet.',
        },
        attendanceConfigEdit: {
            title: 'Anwesenheitsvorlage bearbeiten',
            subtitle: 'Felder, Mitgliedstypen und Gruppen einer Vorlage konfigurieren.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Hier bearbeitest du eine einzelne Anwesenheitsvorlage - ihren Namen, wen sie einträgt und die Felder.',
            nameTitle: 'Name',
            nameText: 'Gib der Vorlage einen eindeutigen Namen (z.B. „Übungsabend", „Jugenddienst").',
            userTypesTitle: 'Mitgliedstypen',
            userTypesText: 'Kreuze die Mitgliedstypen an, deren Mitglieder bei jeder Anwesenheit mit dieser Vorlage '
                + 'erwartet werden, zum Beispiel das ganze Team. Sie ergänzen die Gruppen: Wer einem gewählten Typ oder '
                + 'einer Gruppe angehört, steht auf der Liste, und wer beidem angehört, genau einmal. Ist kein Typ '
                + 'angekreuzt, tragen nur die Gruppen jemanden ein. Jede Änderung wird sofort gespeichert.',
            groupsTitle: 'Gruppen',
            groupsText: 'Wähle die Mitgliedergruppen aus, deren Mitglieder bei einer Anwesenheit mit dieser Vorlage erwartet werden. '
                + 'Wer eine Anwesenheit startet, sieht Mitgliedstypen und Gruppen der Vorlage vorausgewählt und kann sie für diese eine Liste ändern.',
            fieldsTitle: 'Felder',
            fieldsText: 'Füge Felder hinzu, die pro Mitglied in einer Anwesenheitssitzung erfasst werden. Jedes Feld wird '
                + 'direkt in der Liste bearbeitet, so wie die Felder eines Termins: Name, Typ (Text, Zahl, Ja/Nein, '
                + 'Auswahl, Datum/Uhrzeit, Mitglied), Pflichtfeld und Standardwert stehen in seiner Karte. Alle Felder '
                + 'werden zusammen mit „Felder speichern“ gespeichert; das Löschen eines Feldes fragt vorher nach.',
            fieldsLineText: 'Jedes Feld steht in einer Zeile mit Name und Typ. Das Sternchen macht es zum Pflichtfeld, und bei einem Mitgliederfeld trägt das Personen-Symbol die genannten Mitglieder automatisch als anwesend ein. Der Pfeil neben dem Papierkorb öffnet die übrigen Einstellungen.',
            autoAttendTitle: 'Automatische Anwesenheit',
            autoAttendText: 'Felder mit der Option „Automatisch zur Anwesenheit hinzufügen" markieren Mitglieder automatisch als anwesend, wenn sie in der Sitzung erscheinen.',
            widthTitle: 'Breite und Vorschau',
            timeRulesTitle: 'Vor- und Nachbereitung',
            timeRulesText: 'Manche bereiten einen Termin vor oder räumen danach auf, etwa Jugendwarte oder Ausbilder. '
                + 'Unter „Vor- und Nachbereitung“ legst du fest, wem dafür wie viele Minuten gutgeschrieben werden. Jede Regel '
                + 'nennt die Personen mit der gleichen Auswahl wie überall sonst: Mitgliedstypen, Gruppen, Tags oder einzelne '
                + 'Mitglieder, verknüpft mit „und“ oder „oder“.',
            timeRulesSaveText: 'Die Karte erscheint, sobald die Vorlage angelegt ist. Die Regeln speicherst du mit „Regeln '
                + 'speichern“ in der Karte, unabhängig vom Speichern der Vorlage oben.',
            timeRulesMatchText: 'Passen mehrere Regeln auf eine Person, zählt jeweils die größte Vorbereitung und die größte '
                + 'Nachbereitung, nicht die Summe. Jede neue Anwesenheitsliste übernimmt die Regeln, bereits angelegte Listen '
                + 'behalten ihre. Wird eine Gruppe oder ein Tag einer Regel gelöscht, gilt die Regel für niemanden mehr, bis du '
                + 'neu festlegst, für wen sie gilt.',
            widthText: 'Mit dem Schieberegler „Breite“ in der Karte eines Feldes legst du fest, ob es ein Viertel, ein '
                + 'Drittel, die Hälfte, zwei Drittel, drei Viertel oder die ganze Zeile einnimmt. Schmale Felder stehen nebeneinander, solange eine Zeile sie fasst. Die Vorschau unter der '
                + 'Liste zeigt, wie die Sitzung dadurch aussieht; dort lässt sich ein Feld auch an der rechten Kante breiter '
                + 'oder schmaler ziehen.',
            tip: 'Die Reihenfolge der Felder änderst du mit den Pfeilen an jeder Karte, am Rechner zusätzlich durch Ziehen am '
                + 'Griff daneben oder in der Vorschau. Die neue Reihenfolge gilt, sobald du die Felder speicherst.',
        },
        inventoryDetail: {
            title: 'Inventar - Details',
            subtitle: 'Statistiken und Gegenstände eines einzelnen Inventars.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du die Details eines einzelnen Inventars mit Statistiken und Listen.',
            headerTitle: 'Kopfzeile und Bearbeiten',
            headerText: 'Neben dem Namen stehen die Abzeichen des Inventars: wem es gehört, ob es Größen führt und '
                + 'ob es einheitlich oder eine Sammlung ist, bei einer Sammlung dazu die Zahl ihrer Arten. Wer das '
                + 'Inventar bearbeiten darf, kommt über „Inventar bearbeiten“ direkt in dessen Einstellungen und von '
                + 'dort über „Zum Bestand“ wieder hierher. Hat das Inventar ein Foto, steht es neben dem Namen.',
            statsTitle: 'Statistiken',
            statsText: 'Oben siehst du die Gesamtzahlen: wie viele Gegenstände insgesamt, verfügbar, zugewiesen und verloren sind. Bei Inventaren mit Größen werden die Zahlen auch pro Größe aufgeschlüsselt.',
            barText: 'Unter jeder Größe liegt ein dünner Streifen. Grün ist, was frei im Regal liegt, orange, was '
                + 'Mitglieder haben, und rot, was gerade verliehen oder verloren ist. So siehst du auf einen Blick, '
                + 'ob in einer Größe noch etwas frei ist. Fahre mit der Maus darüber, dann stehen die drei Zahlen '
                + 'auch als Text da. Bei einer Größe ohne Bestand bleibt der Streifen leer.',
            lostTitle: 'Verlorene Gegenstände',
            lostText: 'Alle als verloren markierten Gegenstände werden hier aufgelistet.',
            freeTitle: 'Verfügbare Gegenstände',
            freeText: 'Gegenstände, die keinem Mitglied zugewiesen sind. Du kannst sie direkt einem Mitglied zuweisen. '
                + 'Ist ein Gegenstand schon für einen laufenden Vorgang vorgesehen, steht statt „Zuweisen“ der Vorgang '
                + 'an der Karte. Jede Karte zeigt das Symbol und die Art des Gegenstands.',
            procurementTitle: 'Offene Beschaffungen',
            procurementText: 'Beschaffungsanfragen für dieses Inventar. Du kannst hier auch neue Beschaffungen erstellen.',
            dummyCreateProcurement: 'Beschaffung erstellen',
            lentOut: 'Verliehen',
            itemsTitle: 'Alle Gegenstände',
            itemsText: 'Hier siehst du alle Gegenstände in einer Tabelle mit Aktionen zum Bearbeiten, Zuweisen und Löschen.',
            movementText: 'Gehört ein Gegenstand gerade zu einem laufenden Vorgang, steht neben seinem Namen „Im Vorgang“ '
                + 'mit der Nummer. Das gilt auch, wenn er nur für eine Ausgabe vorgesehen ist und noch im Lager liegt. '
                + 'Ein Klick darauf öffnet den Vorgang. Im Menü des Gegenstands fehlen dann Zuweisen, Aufheben, '
                + 'Verloren und Löschen.',
            batchTitle: 'Viele Gegenstände auf einmal ändern',
            batchText: 'Über „Auswählen“ unter der Suche bekommt jede Zeile ein Kästchen. Das Kästchen im Kopf einer '
                + 'Tabelle wählt deren Zeilen, „Alle angezeigten“ alles, was Suche und Filter gerade zeigen. Unten erscheint '
                + 'dann eine Leiste: Art setzen, Ort setzen, Feld setzen, Tag hinzufügen, Tag entfernen und Kennung '
                + 'entfernen. Die Änderung gilt für alle ausgewählten '
                + 'Gegenstände, auch für die, die die Suche gerade ausblendet; die Leiste zeigt, wie viele das sind. '
                + 'Die Auswahl bleibt nach einer Änderung stehen, so lassen sich Art und Tag nacheinander setzen.',
            batchMoreText: '„Ort setzen“ legt alle in eine Kiste des Lagers oder nimmt sie aus ihren Kisten. Ein '
                + 'Gegenstand, der gerade verliehen, unterwegs oder verloren ist, bleibt, wo er ist; die Meldung danach '
                + 'zeigt, wie viele geändert wurden und wie viele unverändert geblieben sind. „Feld setzen“ bietet nur '
                + 'die Felder an, die alle ausgewählten Gegenstände haben, und lässt ihre anderen Felder in Ruhe. Ein '
                + 'leerer Wert leert das Feld, außer es muss ausgefüllt sein. „Kennung entfernen“ nimmt nach einer '
                + 'Rückfrage die Kennungen weg. Zusammen mit dem Filter der Spalte „Doppelte Kennung“ lassen sich so '
                + 'doppelt vergebene Kennungen bereinigen.',
            kindBlocksText: 'In einer Sammlung stehen die Gegenstände unter ihrer Art. Jede Art zeigt ihr Foto, sonst '
                + 'ihr Symbol, und eine Art ohne eigenes Symbol das des Inventars.',
            tip: 'Klicke auf einen Gegenstand, um seinen Verlauf zu sehen.',
        },
        inventoryEdit: {
            title: 'Inventar bearbeiten',
            subtitle: 'Gegenstände und Größen eines Inventars verwalten.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Hier verwaltest du die Gegenstände und Größen innerhalb eines einzelnen Inventars.',
            settingsTitle: 'Einstellungen',
            settingsText: 'Ändere den Namen, den Typ und ob das Inventar einheitlich oder eine Sammlung ist.',
            uniqueIdsText: 'Mit „Kennungen eindeutig“ darf kein Gegenstand des Inventars die Kennung eines anderen tragen. '
                + 'Groß- und Kleinschreibung und Leerzeichen am Rand zählen dabei nicht, „AB-12“ und „ab-12“ sind '
                + 'dieselbe Kennung. Der Schalter ist bei jedem Inventar zunächst an. Kennungen, die schon doppelt '
                + 'vergeben waren, bleiben stehen und sind in der Gegenstandsliste als „doppelt“ markiert. Wer einen '
                + 'solchen Gegenstand speichert, gibt ihm dabei eine andere Kennung. Auch ein Gegenstand, der in dieses Inventar umzieht, braucht eine '
                + 'freie Kennung.',
            pictureTitle: 'Foto',
            pictureText: 'Ein Foto zeigt, wie das Inventar aussieht: auf der Bestandsseite, bei jedem Gegenstand und in '
                + 'der Ausleihe, auch bei Partnerwachen. Ein neues Foto ersetzt das alte, „Foto entfernen“ nimmt es '
                + 'weg. Eine Art bekommt im Fenster der Art ein eigenes Foto und ein eigenes Symbol; ihre Gegenstände '
                + 'zeigen dann diese statt der des Inventars.',
            iconTitle: 'Symbol und Farbe',
            iconText: 'Das Symbol steht neben dem Inventar in allen Listen. Ein Klick in das Suchfeld zeigt alle '
                + 'Symbole nach Gruppen, Tippen grenzt sie ein. Wer ein anderes auswählt, ersetzt das bisherige; '
                + '„Ohne Symbol“ entfernt es. Darunter wählst du eine Farbe. Arten und Behältertypen bekommen ihr '
                + 'Symbol auf dieselbe Weise.',
            fieldsTitle: 'Wo ein Feld angelegt wird',
            fieldsText: 'Ein Feld wird dort angelegt, wo das Ding lebt, zu dem es gehört. Felder des ganzen '
                + 'Inventars stehen auf dieser Seite, Felder einer Art im Fenster der Art, Felder eines einzelnen '
                + 'Gegenstands im Fenster des Gegenstands. Einen Geltungsbereich musst du deshalb nicht mehr wählen.',
            fieldsSharedText: 'Jedes Feld hat den Schalter „Im Verleih zeigen“. Ist er an, sehen Partnerwachen den Wert '
                + 'des Felds im Verleih unter der Art oder dem Einzelstück. Er ist zunächst aus, so bleiben interne Angaben '
                + 'wie eine Inventarnummer oder ein Prüfdatum intern. Felder, die Mitglieder nennen, werden nie geteilt.',
            fieldsKindText: 'Wird beim Bearbeiten oder Anlegen eines Gegenstands eine Art gewählt, erscheinen ihre Felder '
                + 'sofort. Was schon eingetragen war, bleibt bei Feldern mit gleichem Namen stehen. Werte einer früheren '
                + 'Art bleiben am Gegenstand gespeichert, werden aber nicht mehr angezeigt. In der Gegenstandsliste lassen '
                + 'sich die Felder der Arten als eigene Spalten über die Spaltenauswahl einblenden.',
            backTitle: 'Hin und zurück',
            backText: 'Über „Zum Bestand“ kommst du zur Bestandsliste desselben Inventars zurück, und von dort '
                + 'führt „Inventar bearbeiten“ wieder hierher.',
            sizesTitle: 'Größen',
            sizesText: 'Füge Größen hinzu oder bearbeite sie. Jede Größe hat eine Bezeichnung.',
            sizesDragText: 'Die Reihenfolge der Größen änderst du mit den Pfeilen an jeder Zeile, am Rechner zusätzlich durch Ziehen am Griff daneben.',
            dummySettings: 'Einstellungen',
            dummySizes: 'Größen',
            dummyQuickAssign: 'Ausgeben',
            itemsTitle: 'Gegenstände',
            itemsText: 'Hier siehst du alle Gegenstände in einer Tabelle. Du kannst Gegenstände hinzufügen, bearbeiten, zuweisen, zurücknehmen und als verloren markieren.',
            assignTitle: 'Zuweisen & Ausgeben',
            assignText: 'Weise Gegenstände einzeln zu oder nutze „Ausgeben" um automatisch einen neuen Gegenstand zu erstellen und direkt einem Mitglied zuzuweisen.',
            historyTitle: 'Verlauf',
            historyText: 'Jeder Gegenstand hat einen Verlauf, der zeigt, wem er wann zugewiesen oder zurückgegeben wurde.',
            tip: 'Bei externen Inventaren werden Gegenstände automatisch erstellt, wenn du „Ausgeben" nutzt.',
            setsTitle: 'Sets',
            setsText: 'In einem Inventar aus verschiedenen Dingen kannst du Sets anlegen, wenn eure Wache verleiht. Ein Set fasst Ausrüstung zusammen, die meist zusammen verliehen wird, zum Beispiel ein Zelt mit vier Bierbänken. Partnerwachen sehen es als eigene Kachel im Katalog und leihen es als Ganzes aus.',
            setsEditText: 'Klicke auf „Set anlegen“. Gib einen Namen und einen Text für die Partnerwachen ein. Stelle bei jeder Art ein, wie viele Stück ein Set enthält, und schalte einzelne Stücke dazu. Nach dem Speichern kannst du ein Foto hinzufügen. Mit dem Stift änderst du ein Set, mit dem Papierkorb löschst du es; die Ausrüstung bleibt dabei erhalten.',
            sampleSet: 'Zeltpaket',
            sampleSetKind: 'Bierbank',
            sampleSetPiece: 'Zelt SG 30',
        },
        inventoryMove: {
            title: 'Gegenstände verschieben',
            subtitle: 'Ein Inventar aufteilen, ohne die Gegenstände neu anzulegen.',
            whatShown: 'Was kannst du hier tun?',
            whatShownText: 'Du wählst Gegenstände aus diesem Inventar aus und schiebst sie in ein anderes '
                + 'Inventar derselben Wache. Das brauchst du vor allem, wenn ein Inventar in Wahrheit zwei '
                + 'Dinge enthält, etwa „Bundhose leicht" und „Bundhose schwer".',
            keepsTitle: 'Was bleibt',
            keepsText: 'Die Gegenstände bleiben dieselben. Kennung, Verlauf, wer sie gerade hat und wo sie '
                + 'schon überall waren, ziehen mit um. Genau darum verschiebst du sie, statt sie zu löschen '
                + 'und neu anzulegen: beim Neuanlegen wäre all das weg.',
            sizeTitle: 'Was mit der Größe passiert',
            sizeText: 'Die Größenliste gehört zum Inventar, das du verlässt. Gibt es im Ziel eine Größe mit '
                + 'demselben Namen, behält der Gegenstand sie. Sonst kommt er ohne Größe an. In der Liste '
                + 'steht vor dem Verschieben an jedem Gegenstand, was mit seiner Größe geschieht.',
            whyTitle: 'Wozu das gut ist',
            whyText: 'Ob ein Inventar einheitlich oder eine Sammlung ist, lässt sich nur umstellen, wenn nichts '
                + 'mehr daran hängt. Aufteilen ist der andere Weg dorthin, und der ist ohne Verschieben nicht zu haben.',
            tip: 'Wähle erst das Ziel und dann die Gegenstände: dann steht schon an jeder Zeile, ob die '
                + 'Größe mitkommt.',
        },
        inventoryTags: {
            title: 'Tags',
            subtitle: 'Dinge zusammenfassen, die zusammengehören, ohne gleich zu sein.',
            whatIsTitle: 'Was ein Tag ist',
            whatIsText: 'Ein Tag ist eine Eigenschaft eines Gegenstands, die immer gilt und keine '
                + 'Menge kennt. Die zehn Funkgeräte und die zwei Ladestationen sind alle „Funk“, auch wenn '
                + 'sie in verschiedenen Inventaren liegen und nicht dasselbe Ding sind.',
            againstArtText: 'Die Art fasst gleiche Dinge zusammen, das Tag fasst Dinge zusammen, die '
                + 'zusammengehören. Eine Antenne unter „Sonstiges“ trägt dasselbe Tag wie die '
                + 'Funkgeräte, obwohl sie keine Art mit ihnen teilt.',
            pickedTitle: 'Tags werden ausgewählt, nicht getippt',
            pickedText: 'Im Feld am Gegenstand steht, was es schon gibt. Ein neues Wort lässt sich anlegen, '
                + 'sobald das Getippte zu nichts passt, und wird erst beim Speichern wirklich angelegt. So '
                + 'wird aus „orange“ nicht nebenbei ein zweites „organge“.',
            manageTitle: 'Wörter verwalten',
            manageText: 'Unter Inventar verwalten stehen alle Wörter der Abteilung mit der Anzahl der '
                + 'Gegenstände, die sie tragen. Dort lassen sie sich umbenennen, einfärben und löschen; '
                + 'gelöscht wird nur das Wort, die Gegenstände bleiben.',
            filterTitle: 'Nach einem Wort filtern',
            filterText: 'Trägt dort etwas ein Tag, hat die Gegenstandsliste des Inventars eine Spalte '
                + '„Tags“. Über ihren Filter lässt sich die Liste auf ein Wort einschränken. Die Suche über '
                + 'der Liste findet Gegenstände auch über ihre Tags und ihre Art, selbst wenn die Spalte '
                + 'ausgeblendet ist. Auf der Seite eines Gegenstands stehen seine Tags ebenfalls und lassen '
                + 'sich beim Bearbeiten ändern.',
            sameWordTitle: 'Dasselbe Wort bei mehreren Abteilungen',
            sameWordText: 'Groß- und Kleinschreibung und Leerzeichen am Rand spielen keine Rolle: „Funk“, '
                + '„funk“ und „ Funk “ sind ein Wort. Jede Abteilung behält ihre eigene Schreibweise in der '
                + 'Anzeige.',
            clusterText: 'Ein Verband kann Wörter empfehlen. Eine Empfehlung ersetzt nie das Wort einer '
                + 'Abteilung: beide bleiben stehen und meinen ohnehin dasselbe.',
            tip: 'Wenige, klare Wörter nützen mehr als viele. Ein Wort, das nur ein Gegenstand trägt, '
                + 'findet nichts, was die Liste nicht auch zeigt.',
        },
        inventoryTidy: {
            title: 'Arten aufräumen',
            subtitle: 'Gleiche Dinge unter eine Art bringen und Tippfehler geraderücken.',
            whatIsArtTitle: 'Was eine Art ist',
            whatIsArtText: 'Eine Art fasst gleiche Dinge in einer Sammlung zusammen. In der Kiste liegen zwölf '
                + 'Funkgeräte in drei Farben, dazu eine Ladestation und eine Antenne. „Funkgerät“ ist eine Art '
                + 'mit einem Feld „Farbe“; Ladestation und Antenne tragen gar keine Art und liegen lose in der '
                + 'Sammlung, was für alles gilt, das es nur einmal gibt.',
            threeWordsText: 'Die Art steht neben der Bezeichnung und ersetzt sie nicht. „Pager 01“ bleibt '
                + '„Pager 01“ und ist ein Stück der Art „Pager“. Die Größe ist noch einmal etwas anderes: '
                + 'sie gibt an, wie groß etwas ist, die Art gibt an, welches Ding es ist.',
            whereTitle: 'Wo es Arten gibt',
            whereText: 'Nur in einer Sammlung. Ein einheitliches Inventar wird über Größen geordnet und bekommt keine Arten. '
                + 'Umstellen lässt sich das erst wieder, wenn keine Art mehr darin steht.',
            screenTitle: 'Was diese Seite zeigt',
            screenText: 'Oben stehen die Bezeichnungen, die auf den Gegenständen dieses Inventars stehen, '
                + 'mit ihrer Anzahl. So fällt sofort auf, wo dasselbe zweimal geschrieben wurde. Hake die '
                + 'Bezeichnungen an, die dasselbe meinen, und gib der Gruppe eine Art.',
            twoButtonsTitle: 'Die beiden Schaltflächen',
            twoButtonsText: '„Zusammenführen und umbenennen“ setzt die Art und schreibt allen ausgewählten '
                + 'Gegenständen den Namen der Art. Das räumt den Tippfehler wirklich weg, lässt sich aber '
                + 'nicht rückgängig machen. „Nur Art setzen“ lässt jede Bezeichnung stehen.',
            fieldsTitle: 'Felder an einer Art',
            fieldsText: 'Ein benutzerdefiniertes Feld kannst du an eine Art hängen statt an das ganze '
                + 'Inventar. Dann steht das Feld an allen Funkgeräten und nicht an der Ladestation. Die '
                + 'Werte bleiben trotzdem bei jedem Gegenstand einzeln.',
            fieldsWhereText: 'Angelegt wird ein solches Feld dort, wo die Art bearbeitet wird: im Inventar '
                + 'bearbeiten, unter Arten, beim Öffnen einer Art. So wird aus drei Arten „Funkgerät blau“, '
                + '„Funkgerät grün“ und „Funkgerät gelb“ eine Art „Funkgerät“ mit einem Auswahlfeld „Farbe“.',
            tip: 'Es wird nichts von allein gruppiert. Erst wenn du hier auf eine Schaltfläche klickst, '
                + 'entsteht eine Art. So wandert kein Tippfehler versehentlich in die Liste.',
        },
        inventoryCheckMember: {
            title: 'Inventarprüfung - Mitglied',
            subtitle: 'Ausrüstung eines einzelnen Mitglieds prüfen.',
            whatShown: 'Was passiert hier?',
            whatShownText: 'Du prüfst die Ausrüstung eines einzelnen Mitglieds. Für jeden zugewiesenen Gegenstand wählst du den Status.',
            statusTitle: 'Status wählen',
            statusConfirmed: 'Vorhanden - Der Gegenstand ist da.',
            statusNotInPossession: 'Nicht im Besitz - Der Gegenstand fehlt, aber ist nicht verloren.',
            statusLost: 'Verloren - Der Gegenstand ist verschwunden.',
            actionsTitle: 'Weitere Aktionen',
            actionsText: 'Du kannst Gegenstände direkt zuweisen oder zurücknehmen und Notizen hinzufügen. Eine Beschaffung gehört zur leeren Stelle, für die nichts Passendes da ist. Mit dem Schraubenschlüssel meldest du ein Stück als beschädigt: Es bleibt beim Mitglied, wird beim Abschließen mit deiner Notiz als beschädigt gemeldet, und bei einem Inventar gleicher Stücke startet ein Tausch in derselben Größe, sofern eure Wache Bewegungen nutzt.',
            dummyTitle: 'Beispiel: Prüfansicht',
            rapidCheckTitle: 'Schnellprüfung',
            rapidCheckText: 'Die Schnellprüfung zeigt dir Gegenstände einzeln nacheinander an.',
            rapidCheckText2: 'Pro Gegenstand wählst du nur den Status - dann springt die Ansicht automatisch zum nächsten. '
                + 'Über dem Status steht ein Feld für eine Notiz, etwa warum etwas fehlt; sie gehört zum Gegenstand und '
                + 'steht später im Ergebnis der Prüfung.',
            countTitle: 'Mehrere gleiche Gegenstände',
            countText: 'Sind von einem Gegenstand mehrere gefordert, steht vor jeder Zeile eine Nummer: 1/2 und 2/2 bei zwei T-Shirts. In der Schnellprüfung steht dieselbe Nummer über dem Gegenstand, damit klar ist, welches Stück gerade gemeint ist.',
            exchangeTitle: 'Tausch aus der Prüfung heraus',
            exchangeText: 'Über „Tausch" hältst du fest, dass ein Stück ersetzt werden muss. Den Grund wählst du wie bei jedem Tausch: zu klein, zu groß, kaputt oder ein anderer Grund, und die gewünschte Größe steht danach schon neben der aktuellen. Dabei wirst du gefragt, ob der Gegenstand gleich abgegeben wurde: ist er abgegeben, ist der Tausch bereits einen Schritt weiter, sonst ist er nur angekündigt. So oder so geht die Prüfung zum nächsten Gegenstand.',
            partialTitle: 'Teilweise prüfen',
            partialText: 'Du musst nicht alles auf einmal prüfen. Gespeichert wird nur, was du wirklich markiert hast; alles andere behält das Ergebnis der letzten Prüfung.',
            correctTitle: 'Eintrag korrigieren',
            correctText: 'Hält das Mitglied etwas anderes als eingetragen ist, öffnet „Korrigieren" ein Fenster, in dem du festhältst, was es wirklich hat. Bewegt wird dabei nichts: die Ausrüstung liegt schon in den richtigen Händen, nur der Eintrag zieht nach.',
            correctNewText: 'Du wählst entweder einen freien Gegenstand aus dem Bestand der Wache oder legst einen neuen an, mit Größe, Nummer und den Feldern des Inventars. Führt das Inventar Ausrüstung von Wache und Träger nebeneinander, wirst du einmal gefragt, wem der neue Gegenstand gehört.',
            correctOldText: 'Was mit dem bisher eingetragenen Gegenstand passiert, richtet sich danach, wem er gehört: Ausrüstung der Wache geht zurück in deren Lager, Ausrüstung des Trägers zurück an den Träger. Führt der Träger hier kein Lager, wird der Gegenstand entfernt. Im Verlauf des Gegenstands steht die Abgabe danach als Korrektur.',
            noSizeEditTitle: 'Warum sich die Größe nicht ändern lässt',
            noSizeEditText: 'Wir gehen davon aus, dass jeder Gegenstand richtig erfasst ist. Stimmt die Größe nicht, ist es der falsche Gegenstand, und dann gehört ein anderer Gegenstand in den Eintrag und nicht eine andere Zahl.',
            tip: 'Nutze die Schnellprüfung für große Gruppen - so geht die Prüfung viel schneller.',
        },
        inventoryCheckResult: {
            title: 'Prüfungsergebnis',
            subtitle: 'Ergebnis der letzten Inventarprüfung einsehen.',
            whatShown: 'Was zeigt diese Seite?',
            whatShownText: 'Hier siehst du das Ergebnis der letzten Inventarprüfung für ein Mitglied. Jeder Gegenstand wird mit seinem Status angezeigt.',
            tip: 'Von hier aus kannst du die Prüfung erneut starten oder zum nächsten Mitglied wechseln.',
        },
        inventoryCheckContainerWalk: {
            title: 'Behälter-Prüfung',
            subtitle: 'Den Inhalt eines Lagerbehälters per Scan bestätigen.',
            flowTitle: 'Ablauf',
            flowText: 'Im Scan-Feld erfasst du die Items, die du im Behälter vorfindest. Items, die laut System in diesem Behälter liegen sollten, kannst du als bestätigt markieren; fehlende Items bleiben rot. Tauchen zusätzliche Items auf, die das System hier nicht erwartet, werden sie unter „Zusätzlich gefunden" gesammelt.',
            deepText: 'Mit dem Schalter „Auch Unter-Behälter einbeziehen" dehnst du die Prüfung auf alle untergeordneten Behälter aus. Die Prüfung führt dich dann Schritt für Schritt durch jeden Behälter, der etwas enthalten soll - von oben nach unten, jeden Unter-Behälter zuerst zu Ende. So gehst du Raum für Raum und Kiste für Kiste vor, statt eine lange Gesamtliste abzuarbeiten.',
            walkText: 'Mit „Nächster Behälter" und „Vorheriger" wechselst du im Walk-Modus zwischen den Stationen. Scannst du dabei ein Item, das laut System in einem anderen Behälter erwartet wird, wird es trotzdem bestätigt und es erscheint ein Hinweis, wo es eigentlich hingehört. Leere Behälter werden im Walk übersprungen.',
            resultTitle: 'Ergebnis',
            resultText: 'Nach Abschluss landet die Prüfung im Verlauf des Behälters und die als verloren markierten Items werden im Inventar als verloren geführt. Als beschädigt markierte Items zählen als gefunden und werden als beschädigt gemeldet. Was kaputt ist, trägst du danach auf der Seite des Stücks unter „Zustand“ ein.',
            tip: 'Eine offen gelassene Zeile wird beim Abschluss als „fehlend" gewertet.',
        },
        movementDetail: {
            title: 'Ablauf eines Vorgangs',
            subtitle: 'Wie Ausrüstung zwischen Mitglied, Wache und Träger wandert',
            whatIs: 'Worum geht es hier?',
            whatIsText: 'Ein Vorgang ist ein Weg, den ein Ausrüstungsteil zwischen zwei Parteien nimmt: eine Ausgabe, eine Rückgabe oder ein Tausch. Diese Seite zeigt die ganze Kette auf einen Blick.',
            steps: 'Die Schritte',
            stepsText: 'Jeder Schritt legt fest, wer ihn bestätigt, um welches Teil es geht und wo das Teil danach ist. Erledigte Schritte tragen den Namen dessen, der sie bestätigt hat, und den Zeitpunkt. Beim aktuellen Schritt steht der Knopf, sofern du an der Reihe bist, sonst der Hinweis, auf wen gewartet wird.',
            acks: 'Bestätigt, vermerkt, erzwungen',
            acksText: 'Bestätigt heißt: die Partei, der der Schritt gehört, hat selbst bestätigt. Von der Wache vermerkt heißt: die Wache hat für einen Träger eingetragen, der Ember nicht nutzt und deshalb nicht antworten kann. Erzwungen heißt: jemand hat einen Schritt über eine Partei hinweg eingetragen, die hätte antworten können. Das steht dauerhaft im Verlauf.',
            arrival: 'Das ankommende Teil',
            arrivalText: 'Ein Schritt legt fest, welches Teil ankommt. Steht beim Vorgang schon ein Teil, weil es bei der Planung ausgesucht wurde, ist es dort bereits ausgewählt. Du bestätigst es einfach oder suchst ein anderes aus. Ein Teil, das schon ein anderer Vorgang versprochen hat, kannst du nicht wählen.',
            order: 'Ersatz bestellen',
            orderText: 'Liegt nichts Passendes im Lager, klickst du auf „Stattdessen beschaffen“. Der Tausch wartet dann auf die Bestellung und ist in der Liste als „Bestellt“ markiert. Ist die Bestellung da, trägt Ember das neue Teil als Ersatz ein. Willst du doch selbst ein Teil wählen, löschst du die Bestellung.',
            endings: 'Ablehnen und Abbrechen',
            endingsText: 'Wer an der Reihe ist, kann mit einer Begründung ablehnen. Der Vorgang endet dann, und das abgehende Teil geht dorthin zurück, wo es vorher war. Abbrechen geht, solange der Vorgang noch auf der eigenen Seite steht.',
            callOff: 'Einen Tausch abbrechen',
            callOffAtStationText: 'Brichst du einen Tausch ab, nachdem das alte Teil auf der Wache abgegeben wurde, fragt Ember: „Altes Teil dem Mitglied zurückgeben?“ Ja ist schon ausgewählt, dann hat das Mitglied das Teil wieder. Ist das Teil kaputt, wähle Nein, dann bleibt es auf der Wache.',
            callOffAwayText: 'Ist das alte Teil schon unterwegs oder beim Träger, kann Ember den Rückweg planen. Dann startet eine neue Ausgabe genau dieses Teils an das Mitglied, die wie jede andere Ausgabe läuft. Dafür muss deine Wache einen Ablauf für Ausgaben des Trägers an Mitglieder haben, sonst wird das Abbrechen abgelehnt und der Tausch läuft weiter.',
            callOffMemberText: 'Hat das Mitglied das alte Teil noch selbst, gibt es keine Frage: Es behält das Teil einfach.',
            rechain: 'Ablauf wechseln',
            rechainText: 'Manchmal ist ein Vorgang auf einem Ablauf gestartet, der nicht zu dem Teil gehört. Dann stehen dort Schritte, die für die Ausrüstung von jemand anderem geschrieben wurden, und über den Knopf neben der Überschrift des Ablaufs stellst du den Vorgang auf den richtigen Ablauf um. Dabei legst du fest, auf welchem Schritt er danach steht. Das geht nur bei offenen Vorgängen und nur mit dem Recht zur Inventarverwaltung.',
            lossReport: 'Verlustmeldungen',
            lossReportText: 'Meldet eine Wache ein verlorenes Teil, steht oben, was beide Seiten dazu geschrieben haben: die Notiz der Wache und die des Mitglieds vom Melden, jeweils mit dem Namen dahinter. Ein Beleg, den der Verband verlangt hat, hängt daneben und wird von hier heruntergeladen.',
            lossReportEndingsText: 'Ein Verlust hat keinen Rückweg: Es läuft nur die Hälfte mit dem Ersatz. Lehnt der Verband ab, bleibt das Teil vermisst, und die Begründung steht beim Vorgang.',
            tip: 'Die Bezeichnungen der Schritte kommen aus dem Ablauf, den deine Wache unter Inventar eingerichtet hat. Ein abgeschlossener Vorgang behält die Worte, unter denen er gelaufen ist, auch wenn der Ablauf später umbenannt wird.',
        },
        itemDetail: {
            ownerTitle: 'Eigentümer ändern',
            ownerText: 'In einem gemischten Inventar legst du für jeden Gegenstand fest, ob er der Wache oder dem '
                + 'Träger gehört. Ändern kannst du das beim Bearbeiten des Gegenstands, im Inventar wie auf seiner '
                + 'eigenen Seite, solange der Gegenstand im Lager der Wache liegt, also nicht, '
                + 'während ihn jemand hat, er unterwegs ist oder vermisst wird. Dafür brauchst du die Berechtigung, '
                + 'Ausrüstung der Wache und des Trägers anzulegen. Einen Gegenstand eines Trägers, der selbst Ember '
                + 'nutzt, kann die Wache nicht sich selbst zuschreiben.',
            title: 'Gegenstand - Details',
            subtitle: 'Alle Informationen zu einem einzelnen Gegenstand.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du alle Details eines einzelnen Gegenstands.',
            howTo: 'Wie benutze ich diese Seite?',
            howToText: 'Du kannst den Gegenstand bearbeiten, zuweisen oder als verloren melden.',
            metadataTitle: 'Gegenstand-Informationen',
            metadataText: 'Oben siehst du Name, interne ID, Art, Tags, Größe, Status und Besitzer. Über '
                + '„Bearbeiten“ änderst du sie, die Tags eingeschlossen. Symbol und Foto sind die der Art, sonst die '
                + 'des Inventars.',
            fieldValuesText: 'Darunter stehen die Werte der Felder, die den Gegenstand beschreiben: die des Inventars, '
                + 'seiner Art und seine eigenen. Leere Felder fehlen. Hat der Gegenstand gerade keinen Ort, steht dort '
                + 'außerdem die Kiste, in der er zuletzt lag.',
            dummyItemName: 'Helm',
            dummyLostItemName: 'Jacke',
            dummyLostSince: 'Verloren seit 01.05.2026',
            actionsTitle: 'Aktionen',
            actionsText: 'Als Verwalter kannst du zuweisen, aufheben, als verloren oder gefunden markieren.',
            actionsMovementText: 'Gehört der Gegenstand gerade zu einem laufenden Vorgang oder ist er für eine Ausleihe an eine Partnerwache vorgesehen, fehlen Zuweisen, Aufheben und Verloren, bis der Vorgang oder die Ausleihe vorbei ist. Ein verlorener Gegenstand lässt sich weder zuweisen noch aufheben: Er kommt über „Als gefunden melden“ zurück. Gibt es Ersatz für ihn, buchst du ihn mit „Als ersetzt ausbuchen“ aus. Er bleibt dann im Verlustbuch.',
            assignModalTitle: 'Zuweisen',
            assignModalText: 'Wähle ein Mitglied aus der Liste.',
            historyTitle: 'Zuweisungsverlauf',
            historyText: 'Hier siehst du, wem der Gegenstand wann zugewiesen wurde.',
            notesTitle: 'Notizen',
            notesText: 'Als Verwalter kannst du Notizen zum Gegenstand hinterlassen.',
            lossReportTitle: 'Verlust an den Verband melden',
            lossReportText: 'Gehört ein vermisster Gegenstand dem Verband, kannst du den Verlust melden und Ersatz'
                + ' anfragen. Erst damit erfährt der Verband davon; das Markieren als vermisst bleibt bei euch.',
            lossReportNoteText: 'Du schreibst dazu eine eigene Notiz. Was das Mitglied beim Melden geschrieben hat,'
                + ' geht als Hinweis mit und ersetzt deine nicht. Manche Verbände verlangen zusätzlich einen Beleg;'
                + ' dann fragt das Formular danach.',
            tip: 'Über den Zuweisungsverlauf kannst du nachvollziehen, wer den Gegenstand wann hatte.',
            defectTitle: 'Zustand',
            defectSampleName: 'Einsatzjacke Gr. 52',
            defectSampleNote: 'Reißverschluss gerissen',
            defectText: 'Unter „Zustand“ meldest du ein kaputtes Stück als beschädigt und schreibst dazu, was kaputt ist. Bis es repariert ist, wird es nicht ausgegeben und nicht verliehen. Hat ein Mitglied das Stück und gehört es zu einem Inventar gleicher Stücke, wird ein Tausch in derselben Größe gestartet.',
            defectRepairText: 'Ist es wieder heil, klickst du auf „Repariert“. Mit „Notiz ändern“ ergänzt du die Notiz. Mit „Nicht mehr zu reparieren“ meldest du das Stück als verloren; läuft gerade ein Tausch für das Stück, legt der fest, was mit ihm geschieht.',
        },
        exampleFields: {
            phone: 'Telefon',
            birthday: 'Geburtstag',
            emergencyContact: 'Notfallkontakt',
            clothingSize: 'Kleidergröße',
            remark: 'Bemerkung',
            rank: 'Dienstgrad',
            arrival: 'Ankunft',
        },
        dashboardOverview: {
            overviewTitle: 'Übersicht',
            overviewSubtitle: 'Deine Startseite nach dem Anmelden.',
            whatIs: 'Was ist die Übersicht?',
            whatIsText: 'Die Übersicht ist die erste Seite, die du nach dem Anmelden siehst. Hier findest du alles Wichtige auf einen Blick - offene Benachrichtigungen, anstehende Termine, Tausch-Anfragen und den Status deines Profils.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Die Übersichtsseite mit Benachrichtigungen, Anmeldungen und Tausch-Anfragen. Die Statistiken mit Diagrammen zu Anwesenheiten und Mitgliedern stehen unter Monitoring.',
            overviewTip: 'Auf der Übersicht siehst du immer, ob es etwas Neues gibt - auch ohne E-Mail-Benachrichtigungen.',
        },
        newsOverview: {
            overviewTitle: 'Neuigkeiten',
            overviewSubtitle: 'Informiere deine Mitglieder über aktuelle Themen.',
            whatIs: 'Was sind Neuigkeiten?',
            whatIsText: 'Neuigkeiten sind Beiträge, mit denen du alle Mitglieder deiner Wache informieren kannst - zum Beispiel über Änderungen im Dienstplan, Berichte von Veranstaltungen oder allgemeine Ankündigungen. Mitglieder können Beiträge lesen und kommentieren.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'In der Neuigkeiten-Liste siehst du alle veröffentlichten Beiträge. Du kannst neue Beiträge erstellen, bestehende bearbeiten und die Sichtbarkeit auf bestimmte Gruppen einschränken.',
            updateEntryTitle: 'Der Eintrag nach einer Aktualisierung',
            updateEntryText: 'Wurde die Instanz auf eine neue Version gehoben, schreibt Ember einmalig einen Eintrag mit den Änderungen genau dieser Version. Als Absender steht Ember daneben, gelesen wird er nur von der Verwaltung, und der Link darin führt auf das vollständige Änderungsprotokoll. Ein Neustart ohne neue Version schreibt nichts; wer das gar nicht möchte, schaltet es in der Konfiguration der Instanz ab.',
            overviewTip: 'Mitglieder mit aktivierten E-Mail-Benachrichtigungen werden automatisch über neue Beiträge informiert.',
        },
        profileOverview: {
            overviewTitle: 'Mein Profil',
            overviewSubtitle: 'Dein persönlicher Bereich in der Wache.',
            whatIs: 'Was ist das Profil?',
            whatIsText: 'Im Profil siehst du deine persönlichen Daten, deine zugewiesene Ausrüstung, deine Abwesenheiten und deine Einstellungen. Hier kannst du dein Profil vervollständigen und deine Benachrichtigungen konfigurieren.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Dein Profil mit allen Feldern, eine Übersicht deiner Abwesenheiten, die Profile deiner verwalteten Mitglieder, dein persönliches Inventar und die Benachrichtigungs-Einstellungen.',
            documentsTitle: 'Deine Dokumente',
            documentsText: 'Im Profil stehen deine Dokumente, als Erziehungsberechtigte auch die jedes Kindes. '
                + 'Dokumente selbst erstellen, etwa eine Teilnahmebescheinigung, kannst du unter Dokumente → Meine '
                + 'Dokumente. Der Link unter deinen Dokumenten führt dorthin.',
            overviewTip: 'Halte dein Profil aktuell - Pflichtfelder sind mit einem * markiert.',
        },
        manageOverview: {
            overviewTitle: 'Wache verwalten',
            overviewSubtitle: 'Einstellungen und Konfiguration deiner Wache.',
            whatIs: 'Was ist die Wach-Verwaltung?',
            whatIsText: 'Hier findest du alle Einstellungen, die deine Wache betreffen - vom Namen und Logo über den E-Mail-Versand bis hin zur Konfiguration von Anwesenheitsvorlagen und Profilfeldern. Nur Verwalter (Manager) haben Zugriff auf diesen Bereich.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Die allgemeinen Wach-Einstellungen (Name, Logo, E-Mail, Module), die Konfiguration von Anwesenheitsvorlagen und die Konfiguration der Mitglieder-Profilfelder.',
            chatsText: 'Unter „Wachenchats“ legst du Chats für die ganze Wache, eine Gruppe oder einen Tag an. Diesen Punkt siehst du, wenn du Chats bearbeiten darfst, auch ohne andere Rechte in der Verwaltung.',
            pdfTitle: 'Adresse der Instanz auf PDFs',
            pdfText: 'In der Fußzeile jedes exportierten PDFs steht die Adresse dieser Instanz. Wenn deine Wache Listen an '
                + 'Leute weitergibt, die hier kein Konto haben, oder die Instanz von außen gar nicht erreichbar ist, kannst du '
                + 'sie in den Wach-Einstellungen ausblenden. Alles andere bleibt: Logo, Wachname, wer das Dokument erstellt hat und die Seitenzahl.',
            pdfPerDocument: 'Beim Export einer Anwesenheitsliste lässt sich davon für ein einzelnes Dokument abweichen.',
            overviewTip: 'Änderungen an den Einstellungen wirken sich sofort auf alle Mitglieder aus.',
        },
        membersOverview: {
            overviewTitle: 'Mitglieder',
            overviewSubtitle: 'Alle Mitglieder deiner Wache verwalten.',
            whatIs: 'Was ist die Mitgliederverwaltung?',
            whatIsText: 'Hier verwaltest du alle Mitglieder deiner Wache - vom Anlegen und Einladen neuer Mitglieder über die Pflege ihrer Profile bis hin zur Organisation in Gruppen und Tags. Du kannst Mitglieder auch importieren oder als ehemalig markieren.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Mitglieder anlegen, importieren, die Mitgliederliste durchsuchen, Detailprofile ansehen und bearbeiten, Gruppen und Tags verwalten, Profiländerungen prüfen und ehemalige Mitglieder einsehen.',
            cardTitle: 'Kurzprofil',
            cardText: 'Überall, wo ein Mitglied mit Bild und Namen steht, steckt ein Kurzprofil dahinter. Bleib mit der Maus kurz auf dem Namen oder dem Bild, oder tippe am Handy auf das Bild. Dann siehst du die Erziehungsberechtigten, die verwalteten Mitglieder, die Tags und die Gruppen. Das klappt auch bei Erwähnungen in Kommentaren.',
            overviewTip: 'Mitglieder werden per E-Mail eingeladen. Sie können ihr Profil selbst vervollständigen.',
        },
        inventoryModuleOverview: {
            overviewTitle: 'Inventar',
            overviewSubtitle: 'Ausrüstung und Gegenstände deiner Wache verwalten.',
            whatIs: 'Was ist das Inventar?',
            whatIsText: 'Im Inventar verwaltest du alle Ausrüstungsgegenstände deiner Wache - Helme, Stiefel, Kleidung und mehr. Du kannst Gegenstände Mitgliedern zuweisen, Tausch-Anfragen bearbeiten, Beschaffungen planen und Inventarprüfungen durchführen.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Die Inventar-Übersicht mit allen Artikeln, dein persönliches Inventar, Tausch-Anfragen, die Zuweisungs-Übersicht pro Mitglied, die Inventar-Verwaltung mit Größen und Einstellungen, Anforderungsprofile, Inventarprüfungen und Beschaffungen.',
            overviewTip: 'Über Tausch-Anfragen können Mitglieder selbst anfordern, eine Größe zu wechseln.',
        },
        attendanceOverview: {
            overviewTitle: 'Anwesenheit',
            overviewSubtitle: 'Anwesenheit bei Übungen und Terminen erfassen.',
            whatIs: 'Was ist die Anwesenheitserfassung?',
            whatIsText: 'Mit der Anwesenheitserfassung dokumentierst du, wer bei Übungen, Diensten und anderen Terminen dabei war. Du kannst Anwesenheitsvorlagen verwenden, um wiederkehrende Übungen schnell zu starten, und PDF-Berichte erstellen.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Neue Anwesenheiten starten, laufende Sitzungen bearbeiten, vergangene Anwesenheiten einsehen und Berichte als PDF herunterladen.',
            overviewTip: 'Anwesenheitsvorlagen sparst du dir Zeit - sie merken sich, welche Gruppen und Felder benötigt werden.',
        },
        eventsOverview: {
            overviewTitle: 'Termine',
            overviewSubtitle: 'Übungen, Dienste und andere Termine planen.',
            whatIs: 'Was sind Termine?',
            whatIsText: 'Im Terminbereich planst du wiederkehrende Übungen, einmalige Termine und Dienste. Mitglieder können sich zu Terminen an- oder abmelden. Du kannst Termine mit Anwesenheitsvorlagen verknüpfen.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Anstehende Termine, offene Anmeldungen, die Terminverwaltung mit Kategorien und Pausen, und die Möglichkeit neue Termine zu erstellen oder bestehende zu bearbeiten.',
            tabsTitle: 'Aktuell und Vergangen',
            tabsText: 'Die Terminverwaltung hat zwei Reiter für Termine, dazu kommt der Reiter „Terminreihen“. „Aktuell“ zeigt alles, was noch stattfindet: ein wiederkehrender Termin bleibt hier, solange er weiterläuft, und wird nach seinem nächsten Datum einsortiert. „Vergangen“ zeigt, was keinen weiteren Termin mehr hat, das Neueste zuerst.',
            listsText: 'Einmalige Termine stehen in einer Liste nach Datum, jede Zeile mit ihrer Kategorie als Abzeichen. Wiederkehrende Termine stehen darunter in einem eigenen Block. Beide Listen laden weitere Termine auf Knopfdruck nach.',
            filterText: 'Über der Liste kannst du nach Text suchen, eine Kategorie wählen und einen Zeitraum von und bis eingeben. Reiter, Suche und Zeitraum stehen in der Adresse: Du kannst den Link kopieren und später genau diese Ansicht wieder öffnen.',
            eventGroupsTitle: 'Terminreihen',
            eventGroupsText: 'Der Reiter „Terminreihen“ listet alle Terminreihen der Wache. Jede Zeile nennt den ersten und den letzten Tag, die Zahl der Termine und wie die Anmeldungen stehen: „Anmeldungen“ sind die bestätigten, dazu „Offen“ und „Nachrückliste“. Eine abgesagte Terminreihe trägt „Abgesagt“. Ein Klick öffnet ihre Seite, und „Neue Terminreihe“ legt eine an.',
            overviewTip: 'Wiederkehrende Termine werden automatisch während eingestellter Pausen und Ferien ausgeblendet.',
        },
        formsOverview: {
            overviewTitle: 'Umfragen',
            overviewSubtitle: 'Umfragen für deine Mitglieder erstellen.',
            whatIs: 'Was sind Umfragen?',
            whatIsText: 'Mit Umfragen holst du Rückmeldungen, Feedback oder Abfragen bei deinen Mitgliedern ein. Du kannst verschiedene Fragetypen kombinieren - von Multiple-Choice über Bewertungen bis hin zu Freitext. Die Ergebnisse werden automatisch ausgewertet.',
            pagesTitle: 'Was findest du hier?',
            pagesText: 'Die Übersicht mit allen erstellten Umfragen und die Möglichkeit, neue Umfragen Schritt für Schritt zu erstellen.',
            overviewTip: 'Umfragen können auf bestimmte Rollen, Gruppen oder Tags eingeschränkt werden.',
            duplicateTitle: 'Umfrage duplizieren',
            duplicateText: '„Duplizieren" im Menü einer Umfrage legt eine Kopie als Entwurf an, mit Einstellungen, Seiten, Fragen und Einschränkungen. Antworten, Link, Start- und Enddatum werden nicht übernommen. Die Kopie öffnet sich direkt im Editor.',
            respondentsTitle: 'Für wen schon ausgefüllt ist',
            respondentsText: 'Unter jeder offenen Umfrage steht eine Zeile für jede Person, für die du sie ausfüllen kannst: für dich, wenn sie an dich geht, und für jedes deiner verwalteten Mitglieder, an das sie geht. „Beantwortet" oder „Noch offen" zeigt, für wen schon eine Antwort vorliegt. Mit „Ausfüllen" oder „Antwort bearbeiten" öffnest du die Umfrage direkt für diese Person. Lässt die Umfrage keine Änderungen zu, fehlt der Button bei einer schon abgegebenen Antwort.',
        },
        formsEdit: {
            title: 'Formular bearbeiten',
            subtitle: 'Fragen hinzufügen, ändern und sortieren.',
            whatIs: 'Was passiert hier?',
            whatIsText: 'Auf dieser Seite bearbeitest du ein bestehendes Formular. Du kannst Fragen hinzufügen, verändern, löschen und neu anordnen. Alle Änderungen werden erst gespeichert, wenn du auf „Speichern" klickst.',
            questionsTitle: 'Fragen verwalten',
            questionsText: 'Du siehst alle Fragen des Formulars, Seite für Seite. Jede Frage zeigt ihren Typ, ihren Text und ihre Optionen. Einstellungen, Duplizieren, Verschieben und Löschen findest du im Menü mit den drei Punkten.',
            addQuestion: 'Frage hinzufügen',
            typesTitle: 'Fragetypen',
            typesText: 'Du kannst zwischen verschiedenen Typen wählen: Multiple Choice (eine oder mehrere Antworten), Freitext (eigene Antwort schreiben), Bewertung (Skala von 1 bis 5), Ja/Nein und mehr.',
            orderTitle: 'Reihenfolge ändern',
            orderText: 'Ziehe eine Frage an ihrem Griff an eine andere Stelle, auch auf eine andere Seite. Mitglieder sehen die Fragen in genau dieser Reihenfolge.',
            saveTitle: 'Speichern',
            saveText: 'Klicke auf „Speichern", um deine Änderungen zu übernehmen. Solange das Formular noch ein Entwurf ist, werden keine Mitglieder benachrichtigt.',
            tip: 'Du kannst ein Formular auch nach der Veröffentlichung noch bearbeiten. Bereits abgegebene Antworten bleiben erhalten. Nur wer eine schon beantwortete Frage löscht, verliert ihre Antworten, und vor dem Speichern zeigt dir Ember, wie viele das sind.',
        },
        kbFileView: {
            title: 'Datei anzeigen',
            sidebarLabel: 'Datei anzeigen',
            subtitle: 'Inhalte des Wikis lesen und aufrufen.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du den Inhalt einer einzelnen Datei aus dem Wiki. Das kann ein formatierter Text, ein PDF-Dokument, ein Bild oder ein YouTube-Video sein.',
            typesTitle: 'Dateitypen',
            typesText: 'Artikel werden als formatierter Text angezeigt. PDFs werden direkt im Browser geöffnet. Bilder werden angezeigt. YouTube-Videos können direkt abgespielt werden.',
            fileTypesDetailTitle: 'Weitere Dateitypen',
            fileTypesDetailText: 'Neben Artikeln gibt es PDF-Dokumente, Bilder, YouTube-Videos und Weblinks. Jeder Typ wird passend dargestellt.',
            tagsTitle: 'Tags',
            tagsText: 'Unter dem Titel siehst du Tags. Verwalter können Tags hinzufügen oder entfernen, um Dateien zu kategorisieren.',
            relatedTitle: 'Verwandte Dateien',
            relatedText: 'Unter dem Inhalt werden verwandte Dateien angezeigt. Verwalter können Dateien miteinander verknüpfen. Die Suche dafür durchsucht das ganze Wiki, also auch Beschreibungen und Inhalte und alle Unterordner, und zeigt zu jedem Treffer den Ordner an, in dem er liegt.',
            backlinksTitle: 'Wird verwiesen von',
            backlinksText: 'Unter den verwandten Dateien steht, welche anderen Seiten auf diese hier verweisen. Diese Liste entsteht von selbst: sobald jemand irgendwo eine Verknüpfung setzt, taucht seine Seite hier auf. Entfernen lässt sie sich nur dort, wo sie gesetzt wurde. Seiten, die du nicht öffnen darfst, werden weggelassen und auch nicht mitgezählt.',
            moveTitle: 'Datei verschieben',
            moveText: 'Über „Verschieben" im Menü mit den drei Punkten legst du die Datei in einen anderen Ordner. Dafür brauchst du Vollzugriff auf die Datei, denn der Zielordner entscheidet darüber, wer sie künftig sieht. Vor dem Verschieben zeigt dir der Dialog, wie weit die Datei danach sichtbar ist. Der Link zur Datei bleibt derselbe.',
            deleteTitle: 'Datei löschen',
            deleteText: 'Gelöschte Dateien wandern in den Papierkorb des Wikis und lassen sich von dort zurückholen, samt Verweisen, Tags und Versionsverlauf.',
            deleteEmbeddedText: 'Ist die Datei auf einer Seite eingebunden, zeigt der Löschdialog vorher, auf welcher. Dort stünde danach nur noch ein Ersatztitel, und bei einer veröffentlichten Seite merkt das von außen niemand.',
            commentsTitle: 'Kommentare',
            commentsText: 'Ganz unten gibt es einen Kommentar-Bereich. Hier können Mitglieder Fragen stellen oder Feedback geben. Deine eigenen Kommentare kannst du ändern und löschen, und wer das Wiki verwaltet, kann auch die Kommentare anderer löschen.',
            shareLinkTitle: 'Teilen-Link',
            shareLinkText: 'Wenn das Wiki öffentlich ist, kannst du einen Link zur Datei kopieren und teilen - auch ohne Login.',
            editTitle: 'Datei bearbeiten',
            editText: 'Wenn du die Berechtigung hast, siehst du oben einen „Bearbeiten"-Button. Damit öffnest du die Datei im Editor und kannst den Inhalt ändern. Alles Weitere zur Datei - Sichtbarkeit, Eigenschaften, Versionen und der PDF-Download - liegt im Menü mit den drei Punkten daneben.',
            versionsTitle: 'Versionsverlauf',
            versionsText: 'Über den Punkt „Versionen" im Menü mit den drei Punkten siehst du alle früheren Versionen dieser Datei. Du kannst ältere Versionen anzeigen und bei Bedarf wiederherstellen.',
            pdfExportTitle: 'Als PDF herunterladen',
            pdfExportText: 'Bei Artikeln und Textdateien steht „Als PDF" oben im Menü mit den drei Punkten. Damit lädst du den Inhalt als PDF herunter - mit Wachenname, Logo und Fußzeile, also direkt zum Ausdrucken oder Weitergeben geeignet.',
            pdfExportWhere: 'Den Download gibt es außerdem direkt in der Dateiliste, bei Dateien von Partnerwachen und auf den öffentlichen Wiki-Seiten.',
            pdfExportFormatting: 'Überschriften, Listen, Tabellen, Zitate und Code-Blöcke bleiben im PDF erhalten. Bilder der eigenen Wache werden mitgedruckt, passend zur Seite verkleinert; ein Bild von anderswo wird durch seinen Beschreibungstext ersetzt.',
            presentationsTitle: 'Präsentationen',
            presentationsText: 'Präsentationen (PowerPoint, OpenDocument) werden automatisch in ein PDF umgewandelt und direkt in der Seite angezeigt. Du kannst also Schulungsfolien hochladen und sofort im Browser ansehen.',
            presentationsFormats: 'Unterstützte Formate: .pptx, .ppt und .odp.',
            presentationsButtons: 'Mit „Präsentieren" startest du die Vollbild-Ansicht. „Original herunterladen" liegt im Menü mit den drei Punkten und gibt dir die Datei so, wie sie hochgeladen wurde.',
            presentationModeTitle: 'Präsentationsmodus',
            presentationModeText: 'Der Präsentationsmodus zeigt das Dokument im Vollbild - eine Seite nach der anderen, wie bei einer echten Präsentation. Das funktioniert für Präsentationen und PDFs.',
            presentationModeKeys: 'Pfeiltasten (links/rechts) oder Leertaste zum Blättern',
            presentationModeClick: 'Klick auf die linke Hälfte = zurück, rechte Hälfte = weiter',
            presentationModeSwipe: 'Auf Touchscreen: wischen zum Blättern',
            presentationModeEsc: 'Escape oder das Schließen-Symbol zum Beenden',
            presentationModeAutoHide: 'Die Steuerung blendet sich nach kurzer Zeit automatisch aus, damit du die Folien ohne Ablenkung sehen kannst. Bewege die Maus, um sie wieder einzublenden.',
            conversionHint: 'Nach dem Hochladen dauert die Umwandlung einen kurzen Moment. Du siehst dabei einen Ladekreisel. Sobald die Umwandlung fertig ist, wird das PDF automatisch angezeigt.',
            reuploadTitle: 'Präsentation aktualisieren',
            reuploadText: 'Unter dem Inhalt findest du einen Button „Erneut hochladen". Damit ersetzt du die Originaldatei und startest die Umwandlung neu - zum Beispiel wenn du eine aktualisierte Version der Folien hast.',
            presentationTip: 'Du kannst den Präsentationsmodus auch für normale PDF-Dateien nutzen - nicht nur für Präsentationen.',
            tip: 'Nutze den Zurück-Pfeil im Browser oder in der Navigation, um wieder zur Ordneransicht zu kommen.',
        },
        kbVersions: {
            title: 'Versionsverlauf',
            sidebarLabel: 'Versionsverlauf',
            subtitle: 'Änderungen an einer Datei nachverfolgen und wiederherstellen.',
            whatIs: 'Was ist der Versionsverlauf?',
            whatIsText: 'Jedes Mal, wenn jemand eine Datei speichert, wird eine neue Version angelegt. Hier siehst du alle Versionen mit Datum und dem Namen der Person, die die Änderung gemacht hat.',
            listTitle: 'Versionen anzeigen',
            listText: 'Die aktuellste Version steht ganz oben. Du kannst jede ältere Version aufrufen, um zu sehen, wie der Text damals aussah.',
            diffTitle: 'Unterschiede anzeigen',
            diffText: 'Mit dem Button „Unterschied" siehst du, was sich zwischen zwei Versionen geändert hat. Gelöschter Text ist rot markiert, neuer Text ist grün.',
            restoreTitle: 'Frühere Version wiederherstellen',
            restoreText: 'Mit dem Wiederherstellen-Button kannst du eine ältere Version wieder aktivieren. Die aktuelle Version bleibt dabei erhalten.',
            revertConfirmText: 'Vor dem Wiederherstellen wirst du in einem Dialog gefragt, ob du sicher bist.',
            blocksTitle: 'Artikel aus Blöcken',
            blocksText: 'Bei einem Artikel, der mit dem Seiten-Editor geschrieben wurde, kannst du alte Stände ansehen, aber nicht wiederherstellen. Gespeichert wird der aus den Blöcken erzeugte Text - nach dem Zurücksetzen würde der Artikel etwas anderes enthalten, als seine Blöcke ergeben.',
            current: 'aktuell',
            tip: 'Der Versionsverlauf ist nur für Artikel verfügbar, nicht für PDFs oder Bilder.',
        },
        pages: {
            title: 'Öffentliche Seiten',
            subtitle: 'Seiten erstellen, die ohne Anmeldung sichtbar sind.',
            whatIs: 'Was sind öffentliche Seiten?',
            whatIsText: 'Öffentliche Seiten sind Webseiten, die jeder sehen kann. Besucher brauchen kein Konto und keine Anmeldung. So kannst du Informationen mit der ganzen Welt teilen.',
            whatIsText2: 'Du kannst zum Beispiel eine Willkommens-Seite, eine Vorstellung deiner Wache oder Kontaktdaten als öffentliche Seite anlegen.',
            listTitle: 'Die Seitenliste',
            listText: 'In der Übersicht siehst du alle Seiten mit ihrem Status. Umsortieren geht mit den Pfeilen an jeder Zeile, am Rechner zusätzlich durch Ziehen am Griff daneben.',
            listText2: 'Untergeordnete Seiten werden eingerückt dargestellt. Neben dem Titel steht der URL-Pfad der Seite.',
            exampleTitle: 'So sieht die Liste aus',
            statusTitle: 'Status einer Seite',
            statusText: 'Jede Seite hat einen Status:',
            statusPublished: '- Die Seite ist für alle sichtbar.',
            statusUnlisted: '- Die Seite öffnet sich für alle, die ihren Link haben.',
            statusDraft: '- Die Seite ist nur im Editor sichtbar.',
            statusUnlistedText: 'Eine Seite, die nur über ihren Link erreichbar ist, steht in keinem Menü und in keiner Sitemap und wird von Suchmaschinen nicht erfasst. Sie steht außerdem außerhalb der Seitenstruktur: Sie hat keine Seite über sich und kann keine Unterseiten haben. Den Link findest du in der Seitenliste; ein neuer Link beendet jede Kopie des bisherigen.',
            landingTitle: 'Startseite festlegen',
            landingText: 'Eine Seite kann als Startseite markiert werden. Sie wird dann als Erstes angezeigt, wenn jemand den öffentlichen Bereich deiner Wache besucht.',
            landingText2: 'Die Startseite erkennst du am Stern-Symbol neben dem Titel.',
            createTitle: 'Neue Seite erstellen',
            createText: 'Klicke auf den Button „Seite erstellen" oben rechts. Es öffnet sich ein Dialog, in dem du einen Titel und optional eine übergeordnete Seite auswählst.',
            createText2: 'Nach dem Erstellen wirst du direkt zum Editor weitergeleitet.',
            createModalTitle: 'So sieht der Erstellen-Dialog aus',
            editorTitle: 'Der Seiten-Editor',
            editorText: 'Im Editor bearbeitest du den Inhalt einer Seite. Oben siehst du die Seiteneinstellungen. Darunter baust du das Layout mit Zeilen und Zellen.',
            editorText2: 'Oben rechts findest du Buttons zum Umschalten zwischen Bearbeiten und Vorschau, und einen Speichern-Button.',
            metadataTitle: 'Seiteneinstellungen',
            metadataText: 'Jede Seite hat folgende Einstellungen:',
            metaFieldTitle: 'Der angezeigte Name der Seite.',
            metaFieldSlug: 'Der Abschnitt in der Web-Adresse (z. B. „ueber-uns").',
            metaFieldParent: 'Ordnet die Seite einer anderen unter.',
            metaFieldDescription: 'Eine kurze Beschreibung der Seite.',
            editorDummyTitle: 'So sehen die Einstellungen aus',
            layoutTitle: 'Das Layout: Zeilen und Zellen',
            layoutText: 'Jede Seite besteht aus Zeilen. Jede Zeile hat eine oder mehrere Zellen. In jeder Zelle platzierst du einen Inhalt.',
            layoutText2: 'Du kannst eine Zeile in bis zu vier Spalten aufteilen. Zwischen den Zeilen kannst du neue Zeilen einfügen.',
            layoutDummyTitle: 'So sieht das Layout aus',
            contentTypesTitle: 'Inhaltstypen',
            contentTypesText: 'Jede Zelle hat einen Typ:',
            contentTypeMarkdown: 'Formatierter Text mit Überschriften, Listen und Links.',
            contentTypeImage: 'Ein Bild, das du hochladen kannst. In den Bildeinstellungen legst du fest, ob es links, mittig oder rechts steht, wenn es schmaler als seine Spalte ist, etwa mit einer maximalen Höhe.',
            contentTypeVideo: 'Ein YouTube-Video oder eine andere Video-URL.',
            contentTypeNewsTeaser: 'Verweist auf eine Neuigkeit der Wache und zeigt sie immer mit ihrem aktuellen Titel, Datum und Anfang. Gesucht wird nach dem Titel, die neuesten zuerst, mit „Mehr anzeigen" kommen ältere dazu. Der Block zeigt allen Lesern dasselbe, deshalb stehen auf einer Seite nur Neuigkeiten aus dem öffentlichen Blog zur Wahl, in einer Neuigkeit oder einem Wiki-Artikel alle veröffentlichten Neuigkeiten, die alle Mitglieder lesen dürfen, auch interne. Neuigkeiten nur für einen Teil der Wache lassen sich nicht wählen und nicht speichern. Ist eine Neuigkeit hier nicht mehr verfügbar, zeigt der Block einen Hinweis.',
            contentTypeFeaturedEvent: 'Zeigt einen Termin immer mit seinem aktuellen Namen, seiner Zeit und einem Link. Auf einer Seite stehen nur Termine aus dem öffentlichen Kalender zur Wahl, in einer Neuigkeit oder einem Wiki-Artikel alle Termine, die alle Mitglieder sehen dürfen, auch interne. Termine nur für einen Teil der Wache lassen sich nicht wählen und nicht speichern.',
            contentTypeFinanceBudgets: 'Zeigt die Budgets des laufenden Geschäftsjahres mit Kategorie, Ausgaben, Einnahmen, dem Stand und den Tagen des Jahres. Buchungen und Namen zeigt der Block nie. Er zeigt die Budgets nur, solange in den Finanzeinstellungen die Budgets öffentlich sind, sonst steht dort ein Hinweis. Den Baustein gibt es nur für Seiten.',
            previewTitle: 'Vorschau',
            previewText: 'Klicke auf den Vorschau-Button oben rechts, um zu sehen, wie die Seite für Besucher aussieht.',
            saveTitle: 'Speichern',
            saveText: 'Klicke auf den Speichern-Button oben rechts. Ungespeicherte Änderungen werden durch einen Hinweis markiert.',
            managerTitle: 'Verwalter-Funktionen',
            managerText: 'Verwalter haben zusätzliche Möglichkeiten:',
            managerPublish: 'Seiten veröffentlichen oder zurückziehen.',
            managerLanding: 'Eine Seite als Startseite festlegen.',
            managerDelete: 'Seiten endgültig löschen.',
            tip: 'Erstelle zuerst einen Entwurf und prüfe die Vorschau, bevor du eine Seite veröffentlichst.',
            dummyPage1: 'Willkommen',
            dummySlug1: 'willkommen',
            dummyPage2: 'Termine',
            dummySlug2: 'termine',
            dummyPage3: 'Kontakt',
            dummySlug3: 'kontakt',
            dummyNewTitle: 'Über uns',
            dummyMetaDesc: 'Informationen über unsere Jugendfeuerwehr.',
        },
        pageEditor: {
            title: 'Seite bearbeiten',
            subtitle: 'Im Editor gestaltest du Inhalt und Layout deiner öffentlichen Seite.',
        },
        media: {
            title: 'Medien',
            subtitle: 'Bilder und Dateien der Wache zentral verwalten.',
            whatIs: 'Was ist die Medienverwaltung?',
            whatIsText: 'Hier liegen alle Dateien der Wache an einer Stelle - Bilder, PDFs und andere Anhänge. Du erreichst sie aus jedem Editor heraus: aus den öffentlichen Seiten, aus Neuigkeiten, aus dem Wiki und aus jedem Textfeld, das Bilder erlaubt. Du kannst sie in Ordner einsortieren und mit farbigen Tags markieren.',
            uploadTitle: 'Dateien hochladen',
            uploadText: 'Klicke auf „Datei hochladen" und wähle eine oder mehrere Dateien aus. Wenn ein Ordner ausgewählt ist, landet die Datei direkt darin. Lädst du eine Datei hoch, die es schon gibt, wird sie kein zweites Mal gespeichert - du bekommst die vorhandene zurück.',
            ownTitle: 'Eigene Uploads',
            ownText: 'Wer keine Rechte an Seiten, Neuigkeiten oder Wiki hat, darf trotzdem Bilder hochladen und einfügen, sieht in der Auswahl aber nur die eigenen Uploads. Angezeigt werden die Bilder danach für alle, die den Inhalt lesen dürfen.',
            foldersTitle: 'Ordner',
            foldersText: 'Erstelle Ordner, um Dateien thematisch zu gruppieren. Ordner können auch verschachtelt werden. '
                + 'Ziehe eine Datei mit der Maus auf einen Ordner in der Seitenleiste, auf eine Ordnerkachel oder auf einen '
                + 'Schritt im Pfad darüber, um sie dorthin zu verschieben. Hast du mehrere Dateien ausgewählt und ziehst eine '
                + 'davon, wandern alle ausgewählten mit.',
            tagsTitle: 'Tags',
            tagsText: 'Tags sind farbige Marker. Eine Datei kann mehrere Tags haben. Über die Tag-Leiste filterst du die Anzeige.',
            pruneTitle: 'Unbenutzte aufräumen',
            pruneText: 'Dateien, auf die nichts mehr verweist, sind rot markiert. Mit „Aufräumen" werden sie dauerhaft gelöscht. Dateien, die jemand selbst hochgeladen hat, bleiben dabei erhalten.',
            tip: 'Achte beim Hochladen auf passende Dateigrößen - große Bilder verlangsamen das Laden deiner öffentlichen Seiten.',
        },
        pageForms: {
            title: 'Kontaktformulare',
            subtitle: 'Formulare, die Besucher deiner öffentlichen Seiten ausfüllen können.',
            whatIs: 'Was sind Kontaktformulare?',
            whatIsText: 'Kontaktformulare sind öffentlich beantwortbare Formulare - zum Beispiel ein Rückrufwunsch oder eine Anfrage. Du baust sie hier und bettest sie über die FORMS_CTA-Zelle in eine Seite ein.',
            createTitle: 'Neues Formular erstellen',
            createText: 'Klicke auf „Neues Formular" und gib einen Titel sowie eine kurze Beschreibung an. Frage nur das ab, was du wirklich brauchst - Kontaktformulare nutzen nur Text-, Auswahl- und Datumsfragen.',
            embedTitle: 'In eine Seite einbetten',
            embedText: 'Im Seiten-Editor fügst du eine FORMS_CTA-Zelle hinzu und wählst dein Kontaktformular aus. Die Antworten landen wie bei den internen Umfragen unter den Auswertungen.',
            tip: 'Halte Kontaktformulare kurz - drei bis fünf Felder reichen für die meisten Anfragen.',
        },
        pagePolls: {
            title: 'Umfragen',
            subtitle: 'Öffentliche Umfragen, die Besucher deiner Seiten beantworten können.',
            whatIs: 'Was sind Umfragen?',
            whatIsText: 'Umfragen sind ein zweiter, öffentlicher Formulartyp. Anders als Kontaktformulare zeigen sie nach der Abgabe die aggregierten Ergebnisse an und unterstützen Auswahl-, Bewertungs- und Likert-Fragen.',
            createTitle: 'Neue Umfrage erstellen',
            createText: 'Klicke auf „Neue Umfrage", lege die Fragen fest und veröffentliche das Formular. Erst veröffentlichte Umfragen nehmen Antworten entgegen.',
            embedTitle: 'In eine Seite einbetten',
            embedText: 'Über die POLL_EMBED-Zelle bindest du die Umfrage in eine Seite ein. Die Besucher sehen direkt die Frage; nach dem Absenden zeigt die Zelle eine kleine Auswertung.',
            tip: 'Eine kurze Frage pro Umfrage funktioniert am besten. Mehrere Fragen senken die Beteiligung deutlich.',
        },
        federationPartner: {
            title: 'Föderationspartner',
            sidebarLabel: 'Partner verwalten',
            subtitle: 'Gemeinsame Inhalte mit einer Partnerwache verwalten.',
            whatIs: 'Was ist diese Seite?',
            whatIsText: 'Hier siehst du die Einstellungen für eine einzelne Partnerwache. Du kannst festlegen, welche Inhalte ihr miteinander teilt - zum Beispiel Wiki oder Quiz-Kataloge.',
            capabilitiesTitle: 'Geteilte Inhalte (Fähigkeiten)',
            capabilitiesText: 'Für jede Inhaltskategorie kannst du einzeln einstellen, ob du Inhalte von der Partnerwache empfangen oder an sie senden möchtest. Aktiviere oder deaktiviere die Schalter nach Bedarf.',
            receiveTitle: 'Empfangen',
            receiveText: 'Wenn du „Empfangen" aktivierst, kannst du die Inhalte der Partnerwache in deiner Station sehen - zum Beispiel ihre Wiki-Dateien.',
            sendTitle: 'Senden',
            sendText: 'Wenn du „Senden" aktivierst, kann die Partnerwache deine Inhalte sehen. Das musst du bewusst erlauben - nichts wird ohne deine Zustimmung geteilt.',
            suspendTitle: 'Partnerschaft aussetzen',
            suspendText: 'Du kannst die Partnerschaft jederzeit aussetzen. Dann werden keine Inhalte mehr geteilt, aber die Verbindung bleibt bestehen. Du kannst sie später wieder aktivieren.',
            tip: 'Besprich mit der Partnerwache vorab, welche Inhalte ihr teilen möchtet - damit es keine Überraschungen gibt.',
        },
        adminDataTracking: {
            title: 'Data Tracking',
            subtitle: 'Inspektor für data_tracking.json - die Metadaten-Quelle für Export, Import und DSGVO.',
            whatIs: 'Was ist Data Tracking?',
            whatIsText: 'Die Datei data_tracking.json beschreibt für jede Tabelle, ob und wie sie beim Stations-Transfer, beim DSGVO-Export und bei der DSGVO-Löschung behandelt wird. Diese Seite ist nur im Dev-Modus sichtbar und dient dazu, neue Tabellen einzupflegen sowie bestehende Einträge zu prüfen.',
            statusesTitle: 'Status',
            statusesText: 'Jede Tabelle hat für Transfer, Export und Löschung einen Status: TRACKED bedeutet bestätigt, UNVERIFIED bedeutet noch zu prüfen. Filter und Batch-Aktionen helfen dir, ganze Gruppen schnell zu aktualisieren.',
            strategiesTitle: 'Löschstrategien',
            strategiesText: 'Pro Spalte wird festgelegt, was bei DSGVO-Löschung passiert: DELETE_EXPLICIT, CASCADE, NULL, ANONYMIZE oder RETAIN. Bei CASCADE-Einträgen wird die effektive Strategie der Eltern-Tabelle eingeblendet, um irreführende Ketten sichtbar zu machen.',
            tip: 'Diese Seite ist nur im Dev-Modus erreichbar. In Produktions-Builds ist die Route deaktiviert.',
        },
        adminApiStatus: {
            title: 'API-Status',
            subtitle: 'Übersicht über alle Endpunkte und deren Antwortzeiten.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du eine Übersicht aller Endpunkte der Plattform. Du kannst sehen, wie schnell sie antworten, wie oft sie aufgerufen werden und ob es Fehler gibt.',
            summaryTitle: 'Zusammenfassung',
            summaryText: 'Oben siehst du drei Karten: die Gesamtanzahl der Anfragen, die durchschnittliche Antwortzeit und die Anzahl der Serverfehler. Darunter findest du Diagramme zum zeitlichen Verlauf.',
            metricsTitle: 'Was bedeuten die Spalten?',
            metricsText: 'Jede Zeile zeigt einen Endpunkt. Die Spalten sind: Endpunkt, Anzahl, Durchschnitt, Minimum, Maximum und Fehlerrate. Klicke auf eine Zeile für mehr Details.',
            tabsTitle: 'Tabs',
            tabsText: 'Über die Tabs kannst du zwischen den langsamsten, schnellsten und fehlerhaften Endpunkten wechseln.',
            exampleTitle: 'So sieht die Tabelle aus',
            tip: 'Diese Seite ist nur für Admins sichtbar. Normale Mitglieder können sie nicht aufrufen.',
        },
        adminDiscovery: {
            title: 'Discovery-Netzwerk',
            subtitle: 'So findet deine Instanz andere Ember-Instanzen - und wird selbst gefunden.',
            whatIs: 'Was macht Discovery?',
            whatIsText: 'Discovery ist ein zweistufiger Mechanismus, mit dem Ember-Instanzen voneinander erfahren. Erstens schicken sie sich gegenseitig signierte "Pings"; zweitens kann jeder über einen öffentlichen Endpunkt sehen, welche Wachen eine Instanz veröffentlicht. Discovery erlaubt es dir also, ohne vorherige Föderation interessante Partner zu entdecken.',
            peersTitle: 'Peers (bekannte Instanzen)',
            peersText: 'Jede Zeile in der Liste ist eine andere Ember-Instanz. Die Quelle zeigt, wie sie zu dir gekommen ist:',
            peersSourceBootstrap: 'Föderation - automatisch von einem bestehenden Föderations-Partner übernommen.',
            peersSourceGossip: 'Gossip - durch eine andere Instanz angekündigt, die sie kennt.',
            peersSourceManual: 'Manuell - von einem Admin (dir) eingetragen.',
            settingsTitle: 'Einstellungen',
            settingsText: 'Du kannst Discovery jederzeit komplett abschalten. Die Tiefe bestimmt, wie viele Hops ein Ping maximal weiterläuft (0 bedeutet "nur was Peers schon wissen"); das Intervall steuert, wie oft alle Peers automatisch angefragt werden.',
            blocklistTitle: 'Blockliste',
            blocklistText: 'Über die Blockliste blockierst du einzelne Basis-URLs oder Public Keys hart - sie werden weder angefragt noch akzeptiert, auch wenn sie über andere Wege empfohlen werden.',
            tip: 'Tipp: Wenn du das Netzwerk gerade erst aufsetzt, drücke nach dem Eintragen einer Instanz "Sofort durchsuchen" - der nächste Pingzyklus läuft sonst erst nach Intervall ab.',
        },
        stationDiscoveryNetwork: {
            title: 'Wachen im Netzwerk',
            subtitle: 'So findest du Wachen aus anderen Ember-Instanzen und filterst nach Entfernung.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Andere Ember-Instanzen können ihre öffentlichen Wachen über das Discovery-Netz teilen. Diese Seite listet alle gefundenen Wachen aus dem Cache deiner Instanz auf - auch ohne eine Föderation. Die Daten werden regelmäßig im Hintergrund aktualisiert; ein manuelles Neuladen ist nicht nötig.',
            filtersTitle: 'Welche Filter gibt es?',
            filtersText: 'Drei Filter helfen dir beim Eingrenzen:',
            filterSearch: 'Suche - durchsucht Name, Ort, Slogan und Tags.',
            filterNearMe: 'Nur in meiner Nähe - versteckt Wachen, die weiter als der Radius entfernt sind. Funktioniert nur, wenn deine eigene Wache Koordinaten hinterlegt hat.',
            filterRadius: 'Radius - wie viele Kilometer der "Nur in meiner Nähe"-Filter umfasst (Standard 100 km).',
            mapTitle: 'Karten- vs. Listenansicht',
            mapText: 'Über die beiden Tabs oben rechts wechselst du zwischen Liste und Karte. Auf der Karte kannst du Wachen anklicken, um Details zu sehen. In der Liste sortiert die App die Treffer nach Entfernung - Wachen ohne Koordinaten erscheinen am Ende.',
            tip: 'Tipp: Damit die Entfernungs-Anzeige funktioniert, muss deine eigene Wache Koordinaten gesetzt haben (Wache → Standort).',
        },
        adminMaps: {
            title: 'Karten & Kacheln',
            subtitle: 'Welcher Karten-Anbieter genutzt wird und wie die Tile-Bilder lokal zwischengespeichert werden.',
            whatIs: 'Was kann ich hier einstellen?',
            whatIsText: 'Die Karten-Komponente nutzt OpenStreetMap-Daten - entweder direkt oder über einen kommerziellen Anbieter. Hier wählst du den Anbieter, hinterlegst falls nötig einen API-Schlüssel und konfigurierst den lokalen Tile-Cache, der die Bilder zwischenspeichert.',
            providersTitle: 'Welche Anbieter gibt es?',
            providersText: 'Vier vorbereitete Anbieter plus eine eigene URL-Vorlage stehen zur Wahl:',
            providerOsm: 'OpenStreetMap Raw - kostenlos, ohne Schlüssel. Für hohe Last laut Nutzungsrichtlinie nicht zulässig.',
            providerStadia: 'Stadia Maps - kostenloser Plan mit 200.000 Anfragen pro Monat, API-Schlüssel erforderlich.',
            providerCommercial: 'Mapbox, MapTiler, Thunderforest - kommerzielle Anbieter mit eigenen Tarifen.',
            providerCustom: 'Eigene URL - wenn du z. B. einen eigenen Tile-Server betreibst.',
            geocodingTitle: 'Adresssuche',
            geocodingText: 'Ist eine Adresssuche eingestellt, können Wachen ihre Adresse mit „Auf der Karte finden" auf die Karte setzen, und „Auf der Karte" sucht einen Ort eines Termins, der noch keine Markierung hat, von selbst. Zur Wahl steht Photon: ohne Serveradresse der öffentliche Server von Komoot, mit Serveradresse ein eigener. Die Suche läuft immer über deinen Server, so dass der Photon-Server nur den gesuchten Text sieht, also die Adresse oder den Ortstext des Termins, und nie die Person, die sucht. Ortstexte gehen so hinaus, wie sie eingetragen sind. Ohne Adresssuche verlässt kein Text die Instanz, und Markierungen werden von Hand gesetzt.',
            cacheTitle: 'Wie funktioniert der Cache?',
            cacheText: 'Jede aufgerufene Kachel wird auf der Festplatte abgelegt. Beim nächsten Aufruf liefert dein Server sie aus - der Anbieter sieht weniger Anfragen und Member-IPs bleiben anonym. Bei einem Ausfall des Anbieters bleiben kürzlich aufgerufene Kacheln verfügbar.',
            tip: 'Tipp: Drücke "Testkachel anfordern" nach einer Schlüssel-Änderung - der Anbieter sollte HTTP 200 zurückgeben.',
        },
        adminTraffic: {
            title: 'Traffic-Monitoring',
            subtitle: 'Datenverkehr je Wache und je Zugriffsart.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Pro Stunde aggregierte Byte-Zähler und Anfragezahlen über alle Wachen hinweg. Du erkennst, wie viel deine Instanz tatsächlich überträgt und woher der Verkehr kommt.',
            bucketsTitle: 'Drei Zugriffsklassen',
            bucketsText: 'Jede Anfrage wird in eine von drei Klassen eingeordnet, damit man echte Nutzer:innen von Föderation und öffentlichen Besuchen unterscheiden kann.',
            bucketAuthenticated: 'Angemeldet - Mitglieder in der App.',
            bucketUnauthenticated: 'Öffentlich - Besucher der öffentlichen Seiten, Feeds und Suchmaschinen.',
            bucketFederation: 'Föderation - andere Ember-Instanzen, die Daten austauschen.',
            controlsTitle: 'Steuerelemente',
            controlsText: 'Mit den drei Auswahlfeldern oben passt du Zeitraum, Kennzahl und Zugriffsart an:',
            controlsWindow: 'Zeitraum - wähle 24 Stunden bis 30 Tage. Je länger der Zeitraum, desto eher lohnt sich das Zoom-Werkzeug unter dem Diagramm.',
            controlsMetric: 'Kennzahl - Ausgang (Bytes), Eingang (Bytes) oder Anfragezahl. Standard ist Ausgang, weil das die operativ interessanteste Zahl ist.',
            controlsBucket: 'Zugriffsart - auf eine der drei Klassen filtern oder alle gleichzeitig zeigen.',
            leaderboardTitle: 'Top-Wachen',
            leaderboardText: 'Unter dem Diagramm siehst du eine Tabelle der Wachen, sortiert nach der gewählten Kennzahl. „Global" steht für Anfragen ohne Wache-Bezug - Admin-Routen, statische Inhalte und Anfragen, deren Wache nicht aufgelöst werden konnte.',
            tip: 'Tipp: Die Daten kommen aus einem In-Memory-Puffer, der alle 30 Sekunden in die Datenbank geschrieben wird. Die letzte angebrochene Stunde ist dadurch immer ein paar Sekunden hinterher.',
        },
        stationTraffic: {
            title: 'Traffic deiner Wache',
            subtitle: 'Übersicht über den Datenverkehr deiner Wache, aufgeschlüsselt nach Zugriffsart.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Pro Stunde gemessene Byte-Zähler und Anfragezahlen für deine Wache. Du siehst, wie viel deine Wache an Verkehr verursacht und ob sie aus öffentlichen Seiten, angemeldeten Mitgliedern oder befreundeten Wachen besteht.',
            bucketsTitle: 'Drei Zugriffsklassen',
            bucketsText: 'Jede Anfrage wird einer von drei Klassen zugeordnet:',
            bucketAuthenticated: 'Angemeldet - Mitglieder deiner Wache in der App.',
            bucketUnauthenticated: 'Öffentlich - Besucher öffentlicher Seiten, Feeds und Pages deiner Wache.',
            bucketFederation: 'Föderation - befreundete Wachen, die Daten von dir abrufen.',
            controlsTitle: 'Steuerelemente',
            controlsText: 'Mit den Auswahlfeldern oben passt du Zeitraum, Kennzahl und Zugriffsart an. Im Diagramm darunter siehst du den Verlauf.',
        },
        stationInsights: {
            title: 'Statistik deiner öffentlichen Seiten',
            subtitle: 'Aufrufzahlen, Herkunftsländer und Verweise für deine öffentlichen Seiten.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Du siehst, wie oft jede deiner öffentlichen Seiten in einem Zeitraum aufgerufen wurde, woher die Besucher kommen (Land) und welche externen Seiten sie geschickt haben. Klicke auf „Details" in der Tabelle, um die Aufschlüsselung einer Seite zu sehen.',
            privacyTitle: 'Datenschutz',
            privacyText: 'Wir messen nur Summen - keine einzelnen Besucher. Konkret:',
            privacyNoIp: 'Keine IP-Adresse wird gespeichert.',
            privacyNoCookies: 'Keine Cookies werden gesetzt - die Statistik braucht keine Einwilligung deiner Besucher.',
            privacyOnlyCountry: 'Das Land kommt aus dem Cloudflare-Header und wird nur als ISO-Code (z. B. „DE") gespeichert.',
            botsTitle: 'Bots',
            botsText: 'Crawler wie Googlebot oder Bingbot werden erkannt und separat gezählt. Standardmäßig blendet die Anzeige Bots aus - du kannst sie mit dem Schalter oben einblenden, um deinen tatsächlichen Roh-Traffic zu sehen.',
            controlsTitle: 'Steuerelemente',
            controlsText: 'Der Zeitraum-Auswahl bestimmt, welche Daten geladen werden. Der „Bots mitzählen"-Schalter ändert nur die Anzeige; die Daten werden weiter getrennt vorgehalten.',
        },
        stationFeeds: {
            title: 'Feeds deiner Mitglieder',
            subtitle: 'Wer einen Kalender oder Benachrichtigungs-Feed eingerichtet hat und ob er noch abgerufen wird.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Jedes Mitglied kann sich in seinem Profil einen persönlichen Zugang einrichten, mit dem sein Kalenderprogramm die Termine der Wache abonniert und sein Feedreader die Benachrichtigungen holt. Diese Seite listet, wer das getan hat, seit wann, und wann zuletzt etwas abgerufen wurde.',
            columnsTitle: 'Die Spalten',
            columnsText: 'Eine Zeile je Mitglied mit einem eingerichteten Zugang:',
            columnMember: 'Mitglied - wem der Zugang gehört.',
            columnSince: 'Eingerichtet - wann der Zugang angelegt wurde.',
            columnCalendar: 'Kalender zuletzt - wann ein Kalenderprogramm die Termine zuletzt geholt hat.',
            columnNotifications: 'Benachrichtigungen zuletzt - wann ein Feedreader die Benachrichtigungen zuletzt geholt hat.',
            columnState: 'Status - „In Benutzung", wenn in den letzten sieben Tagen etwas abgerufen wurde, sonst „Ruht".',
            dormantTitle: 'Was heißt „Ruht"?',
            dormantText: 'Der Zugang besteht, aber seit einer Woche hat ihn nichts mehr abgerufen. Das ist kein Fehler: oft hat das Mitglied den Kalender wieder aus seinem Programm entfernt, ohne den Zugang zurückzuziehen. Ein Kalenderprogramm meldet sich sonst von selbst mehrmals täglich.',
            privacyTitle: 'Was hier nicht steht',
            privacyText: 'Der Zugangsschlüssel selbst wird nie angezeigt. Er ist der ganze Schlüssel zum Kalender einer Person, und wer ihn hat, liest fremde Termine mit. Zurückziehen oder neu erzeugen kann den Zugang nur das Mitglied selbst, in seinem eigenen Profil.',
        },
        adminFeedMetrics: {
            title: 'Feed-Telemetrie',
            subtitle: 'Auslastung, Antwortzeiten und Reader-Statistik der persönlichen Feeds (iCal, RSS, Atom).',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Hier siehst du, wie oft und wie schnell die persönlichen Feeds ausgeliefert werden. Du erkennst auf einen Blick, ob das Feed-System gesund läuft, ob viele Anfragen aus dem Cache beantwortet werden und welche Reader-Programme deine Mitglieder einsetzen.',
            summaryTitle: 'Zusammenfassung',
            summaryText: 'Vier Kacheln oben fassen den Zeitraum auf einen Blick zusammen:',
            summaryTotal: 'Anfragen gesamt - alle Aufrufe (200, 304, 429, Fehler).',
            summaryRendered: 'Vollständig gerendert - Anfragen, die einen frischen Feed-Body produziert haben (Status 200).',
            summaryCache: 'Cache-Treffer (304) - Anfragen, die mit "Not Modified" beantwortet wurden. Hohe Zahlen sind gut: der Server musste nichts neu bauen.',
            summaryAvg: 'Ø Renderzeit - Mittlere Dauer pro Anfrage in Millisekunden.',
            chartsTitle: 'Diagramme',
            chartsText: 'Drei Diagramme zeigen Trends im Detail:',
            chartsByType: 'Anfragen pro Feed-Typ - Linien für iCal, Atom und RSS pro Tag. Praktisch, um zu sehen, welches Format am stärksten genutzt wird.',
            chartsHistogram: 'Latenz-Verteilung - Balken für die fünf Zeitbereiche (siehe unten). So erkennst du sofort, ob viele Anfragen langsam werden.',
            chartsVolume: 'Tägliches Volumen - Gesamtanzahl der Anfragen pro Tag. Spikes lassen auf neue Abonnenten oder aggressive Polling-Intervalle schließen.',
            histogramTitle: 'Latenz-Histogramm: was bedeuten die Buckets?',
            histogramText: 'Jede Anfrage wird beim Erfassen in genau einen der fünf festen Zeitbereiche eingeordnet. Die Summe der fünf Buckets ergibt die Gesamtanzahl pro Tag und Typ. Die Farben sind so gewählt, dass ein gesundes System überwiegend grün/blau aussieht; Rot ist ein klares Warnsignal.',
            bucketFast: 'Cache-Treffer, sehr schnell.',
            bucketGood: 'Normaler Render-Hit.',
            bucketOk: 'Akzeptabel, aber tracken.',
            bucketSlow: 'Spürbar langsam, prüfen.',
            bucketBad: 'Problem - DB, Locking oder Datenmenge.',
            statusTitle: 'Statuscodes',
            statusText: 'Die Statuscode-Tabelle zeigt die Aufschlüsselung über den gesamten Zeitraum. Wichtige Codes:',
            status200: '200 - Frischer Feed-Body wurde gerendert.',
            status304: '304 - Reader hatte bereits die aktuelle Version (Conditional GET). Spart Bandbreite und Rechenzeit.',
            status429: '429 - Rate-Limit getroffen. Der Reader pollt zu häufig (Limit: 1 Anfrage pro Minute pro Token).',
            status500: '500 - Render-Fehler. Sollten extrem selten sein; bei Häufung das Problemprotokoll prüfen.',
            uaTitle: 'Top Reader (User-Agents)',
            uaText: 'Die untere Tabelle listet die häufigsten Reader auf, sortiert nach Anfragezahl. So weißt du, welche Programme deine Mitglieder einsetzen - nützlich, wenn du neue Feed-Features testest oder Support-Anfragen beantwortest.',
            uaPrivacy: 'Wichtig: Die Tabelle ist ein globales Aggregat. Es gibt keine Verknüpfung zu einzelnen Tokens oder Mitgliedern - auch ein Admin mit Datenbankzugriff kann nicht ableiten, welches Mitglied welchen Reader nutzt.',
            retentionTitle: 'Aufbewahrungszeit',
            retentionText: 'Wie lange die Daten vorgehalten werden, steuert der Operator in der Server-Konfiguration unter "metrics.feedStatsRetentionDays" (Standard: 90 Tage). Tägliche Aggregate und inaktive User-Agents älter als dieser Zeitraum werden automatisch entfernt.',
            tip: 'Die Telemetrie wird asynchron geschrieben, damit ein langsamer DB-Schreibvorgang nie eine Feed-Auslieferung verzögert. Werte hier können also einige Sekunden hinter der Echtzeit liegen.',
        },
        adminTasks: {
            title: 'Hintergrundaufgaben',
            subtitle: 'Welche Arbeit Ember von selbst erledigt und wie sie zuletzt lief.',
            whatIs: 'Was zeigt diese Seite?',
            whatIsText: 'Ember erledigt viele Dinge von selbst im Hintergrund. Es verschickt Mails, erinnert an Termine, räumt alte Daten auf und speichert Statistiken. Jede dieser Aufgaben steht hier in einer eigenen Zeile.',
            whatIsText2: 'So siehst du auf einen Blick, ob alles läuft. Eine Aufgabe, die immer wieder fehlschlägt, fällt hier sofort auf.',
            columnsTitle: 'Die Spalten',
            columnsText: 'Die Tabelle zeigt für jede Aufgabe diese Angaben:',
            columnName: 'Aufgabe: der kurze technische Name, unter dem die Aufgabe auch im Anwendungslog steht.',
            columnInterval: 'Rhythmus: wie oft die Aufgabe läuft, zum Beispiel alle 15 Minuten. Manche Aufgaben laufen nur einmal nach dem Start.',
            columnOutcome: 'Letzter Lauf: wie der letzte Durchgang ausgegangen ist.',
            columnStarted: 'Zuletzt gestartet und Dauer: wann der letzte Durchgang begann und wie viele Millisekunden er gedauert hat.',
            columnFailures: 'Fehlschläge: wie oft die Aufgabe seit dem Start fehlgeschlagen ist. Über die Spaltenauswahl kannst du auch alle Läufe und den Zeitpunkt des letzten Fehlschlags einblenden.',
            columnMessage: 'Letzte Fehlermeldung: was beim letzten Fehlschlag schiefging. Fahre mit der Maus darüber, um den ganzen Text zu sehen.',
            outcomesTitle: 'Was bedeuten die Markierungen?',
            outcomesText: 'Die Spalte "Letzter Lauf" zeigt eine farbige Markierung:',
            outcomeSucceeded: 'Der letzte Durchgang hat ohne Fehler geklappt.',
            outcomeRunning: 'Die Aufgabe arbeitet gerade.',
            outcomeFailed: 'Der letzte Durchgang ist fehlgeschlagen. Schau in die Fehlermeldung und ins Anwendungslog.',
            outcomeNotRunYet: 'Die Aufgabe ist seit dem Start noch nicht dran gewesen.',
            refreshTitle: 'Aktualisieren',
            refreshText: 'Die Seite aktualisiert sich nicht von allein. Klicke auf "Aktualisieren", um den neuesten Stand zu sehen.',
            restartTitle: 'Nach einem Neustart',
            restartText: 'Ember merkt sich diese Angaben nur, solange es läuft. Nach einem Neustart beginnt jede Aufgabe wieder bei "Noch nicht gelaufen". Das ist normal und kein Fehler.',
            tip: 'Manche Aufgaben fangen kleine Fehler selbst ab und schreiben sie nur ins Anwendungslog. Steht hier alles auf Grün, lohnt bei Problemen trotzdem ein Blick ins Log.',
        },
        adminApiStatusDetail: {
            title: 'Endpunkt-Details',
            subtitle: 'Detaillierte Ansicht eines einzelnen Endpunkts.',
            overviewTitle: 'Was zeigt diese Seite?',
            overviewText: 'Hier siehst du eine Detailansicht für einen bestimmten Endpunkt. Du findest die Gesamtanzahl der Anfragen und die durchschnittliche Antwortzeit.',
            statusCodesTitle: 'Statuscodes',
            statusCodesText: 'Das Diagramm zeigt die Verteilung der Antwort-Codes. So erkennst du, welche Codes wie oft vorkommen.',
            recentTitle: 'Letzte Anfragen',
            recentText: 'Die Tabelle zeigt die letzten 100 Anfragen mit Zeitpunkt, Statuscode und Antwortzeit. So kannst du nachvollziehen, wann Fehler aufgetreten sind.',
            exampleTitle: 'So sieht die Seite aus',
            tip: 'Klicke in der Übersicht auf einen Endpunkt, um diese Detailseite zu öffnen.',
        },
        adminBeaconFaults: {
            title: 'Beacon: Fehlerprotokoll',
            subtitle: 'Das Fehlerprotokoll der Instanzen, die hierher melden.',
            whatIs: 'Was steht hier?',
            whatIsText: 'Jeder Eintrag ist ein Fehler, den mindestens eine andere Instanz gemeldet hat. Die Seite liest sich wie das Fehlerprotokoll dieser Instanz: Stufe, Herkunft, Anzahl und Zeitraum stehen an derselben Stelle, und gleiche Fehler sind zusammengefasst, damit du siehst, ob einer bei dreißig Installationen auftritt oder bei einer einzigen.',
            whatIsText2: 'Zu jedem Eintrag steht, in wie vielen Instanzen er aufgetreten ist, wie oft insgesamt, und in welchen Versionen. Namen, Wachen oder Mitglieder stehen nie dabei.',
            readingTitle: 'Damit arbeiten',
            readingText: 'Über die Schalter oben blendest du bestätigte Einträge ein und filterst nach Fehlern oder Warnungen. Jeder Eintrag klappt auf, wenn du ihn anklickst, und zeigt Stacktrace und die Logzeilen, die eine Instanz mitgesendet hat. Ist ein Fehler behoben, hältst du die Version fest, in der das passiert ist, und bestätigst ihn. Die Zahl in der Seitenleiste zählt nur die unbestätigten.',
            tip: 'Sortiere nach der Zahl der betroffenen Instanzen: was viele treffen, ist meist die kleinere Arbeit für die größere Wirkung.',
        },
        adminBeaconReports: {
            title: 'Beacon: Problemmeldungen',
            subtitle: 'Weitergeleitete Problemmeldungen anderer Instanzen.',
            whatIs: 'Was steht hier?',
            whatIsText: 'Diese Meldungen hat jemand an der anderen Instanz von Hand weitergeleitet, oder ihre Betreiber haben die automatische Weiterleitung eingeschaltet. Sie lesen sich wie die Problemmeldungen dieser Instanz, nur steht oben nicht die meldende Person, sondern die Instanz, aus der die Meldung kommt.',
            whatIsText2: 'Aufgeklappt zeigt eine Meldung die Seite, die Version und die Kontaktadresse, die die Betreiber hinterlegt haben. Nur damit kannst du zurückschreiben: eine Antwort über Ember gibt es nicht.',
            readingTitle: 'Damit arbeiten',
            readingText: 'Was du gelesen und erledigt hast, bestätigst du. Die Zahl in der Seitenleiste zählt die unbestätigten, damit du nicht nachsehen musst, ob überhaupt etwas da ist.',
            tip: 'Eine Meldung kann Adressen oder Namen im Fehlertext enthalten, weil eine Fehlermeldung zitiert, was fehlgeschlagen ist. Behandle sie entsprechend.',
        },
        adminBeaconMetrics: {
            title: 'Beacon: Metriken',
            subtitle: 'Die täglichen Zahlen der Instanzen, die welche schicken.',
            whatIs: 'Was steht hier?',
            whatIsText: 'Einmal am Tag schickt eine Instanz, die das eingeschaltet hat, wie viel sie hält: Konten, Wachen, Mitglieder, Ausrüstung. Die Zahlen kommen als Bereiche wie 10-50 und nicht als genaue Werte.',
            whatIsText2: 'Jede Instanz und jede Wache trägt dafür eine eigene Kennung, die für nichts anderes benutzt wird. Die Zahlen zeigen also wie viel, aber nicht von wem.',
            readingTitle: 'Damit arbeiten',
            readingText: 'Über die Tage entsteht ein Bild davon, wie Ember eingesetzt wird: wie viele Instanzen es gibt, wie groß sie sind, und in welchen Versionen sie laufen. Hier gibt es nichts zu bestätigen, deshalb steht in der Seitenleiste auch keine Zahl.',
            tip: 'Einzelne Tage zeigen wenig, weil eine Instanz ausfallen oder neu dazukommen kann. Interessant ist der Verlauf.',
        },
        adminBeacon: {
            title: 'Beacon',
            subtitle: 'Fehler und Zahlen mit anderen Instanzen teilen',
            whatIs: 'Was ein Beacon ist',
            whatIsText: 'Ein Beacon ist eine Ember-Instanz, an die andere Instanzen Fehler, Problemmeldungen und tägliche Zahlen melden. Wer denselben Fehler in dreißig Installationen sieht, weiß etwas, das eine einzelne Instanz nicht wissen kann. Standardmäßig ist alles davon abgeschaltet: ohne ausdrückliche Einstellung verlässt nichts die Instanz. Ein Hauptschalter gibt das Melden überhaupt erst frei, gemeldet wird standardmäßig an https://ember-panel.de.',
            sending: 'Fehler weitergeben',
            sendingText: 'Im Fehlerprotokoll steht neben jedem Eintrag eine Schaltfläche, und mehrere lassen sich ankreuzen und zusammen senden. Wer möchte, kann jeden neuen Eintrag automatisch weitergeben lassen; für die von Hand geschriebenen Problemmeldungen gibt es einen eigenen Schalter, weil das etwas anderes ist. Meldungen mit Bild warten standardmäßig, bis du sie freigibst. Alle Schalter stehen unter Administration → Beacon → Beacon einrichten.',
            sendingPreview: 'Vor dem Senden wird gezeigt, was genau übertragen wird. Fehlermeldungen zitieren, was schiefging; was dabei vor dem Senden ersetzt wird, steht unter „Logzeilen mitsenden“. Weitergeleitete Meldungen enthalten keinen Mitgliedsnamen, keine Mitglieds- und keine Standortkennung, und die Seitenadresse wird ohne Parameter übertragen. Mitgeschickt wird der Ansprechpartner, den du unter Beacon einrichten eingetragen hast.',
            linesTitle: 'Logzeilen mitsenden',
            linesText: 'Mit einem Fehler können die Zeilen aus dem gespeicherten Anwendungslog kurz vor und nach ihm mitgehen. Von Hand kreuzt du dafür „Umgebende Logzeilen mitsenden“ an, die Vorschau zeigt dann genau die Zeilen, die gesendet werden. Beim Senden mehrerer ausgewählter Einträge gibt es dasselbe Kästchen, die Zeilen werden dort aber nicht vorab gezeigt. Automatisch gehen sie nur mit, wenn „Logzeilen automatisch mitsenden“ unter „Neue Fehler automatisch weitergeben“ eingeschaltet ist, standardmäßig ist es aus. Gesendet werden nur Zeilen ab der Stufe INFO und nur so viele, wie ein Beacon auf einmal annimmt; ein Beacon mit einer älteren Version bekommt den Fehler ohne Zeilen.',
            linesReplaced: 'Vor dem Senden werden in Fehlermeldungen und Zeilen ersetzt: E-Mail-Adressen, IP-Adressen, lange Kennungen mit Bindestrichen, Passwörter, Tokens und Codes, die mit ihrem Namen dastehen (etwa „password=…“), und die Vor-, Nach- und Benutzernamen der Konten dieser Instanz. Namen von Personen ohne Konto, Namen mit weniger als drei Buchstaben und Namen, die mit einem anderen Wort zusammengeschrieben sind, erkennt das nicht. Umgekehrt wird ein Name, der auch ein gewöhnliches Wort ist, überall ersetzt: heißt ein Konto „admin“, steht auch in Seitenadressen wie /admin/problems dann [name].',
            numbers: 'Zahlen',
            numbersText: 'Einmal am Tag kann die Instanz melden, wie viel sie hält. Die Zahlen werden vorher in Bereiche eingeteilt (0, <10, 10-50, 50-200, 200-1000, 1000+) statt einer genauen Zahl, denn eine genaue Zahl über Wochen hinweg ist ein Erkennungsmerkmal. Jeder Standort und die Instanz selbst tragen dafür eine eigene Kennung, die für nichts anderes benutzt wird.',
            numbersWhen: 'Die Uhrzeit ergibt sich aus dieser Kennung, damit nicht alle Instanzen gleichzeitig melden. Ein Neustart ändert daran nichts, und ein verpasster Tag wird nicht nachgeholt.',
            receiving: 'Selbst ein Beacon sein',
            receivingText: 'Wer Meldungen entgegennehmen will, schaltet das eigens frei. Gleiche Fehler aus verschiedenen Instanzen werden zusammengefasst, damit daneben steht, wie viele Installationen betroffen sind.',
            copies: 'Kopien und Testinstanzen',
            copiesText: 'Eine aus einem Backup wiederhergestellte Instanz trägt die Kennungen des Originals und meldet unter dessen Namen weiter. Auf Demo- und Entwicklungsinstanzen werden deshalb keine Zahlen gemeldet, Fehler und Meldungen aber schon, wenn sie eingeschaltet sind. Bei einer echten Kopie ändert das Löschen des Schlüssels in data/discovery/ die Kennung für Fehler und Meldungen; die Kennungen der Zahlen liegen in der Datenbank und bleiben.',
            tip: 'Alle Schalter stehen unter Administration → Beacon → Beacon einrichten. Eine Änderung gilt sofort, ein Neustart ist nicht nötig.',
        },
        adminProblemReports: {
            title: 'Problemmeldungen',
            subtitle: 'Was Nutzerinnen und Nutzer selbst gemeldet haben.',
            whatIs: 'Was zeigt die Seite?',
            whatIsText: 'Jede Person kann über die Schaltfläche „Problem melden" beschreiben, was nicht funktioniert. Alle diese Meldungen laufen hier zusammen - mit dem Text, dem Namen und ein paar technischen Angaben, die automatisch mitgeschickt werden.',
            howTo: 'Wie benutze ich die Seite?',
            howToStep1: 'Klicke auf eine Meldung, um sie aufzuklappen und die Details zu sehen.',
            howToStep2: 'Mit dem Haken markierst du eine Meldung als erledigt, mit dem Papierkorb löschst du sie ganz.',
            howToStep3: 'Der Schalter oben links blendet die bereits erledigten Meldungen wieder ein.',
            exampleTitle: 'So sieht die Seite aus',
            exampleText: 'Oben der Schalter und die Sammel-Schaltfläche, darunter eine Karte pro Meldung.',
            detailsTitle: 'Was steckt in den Details?',
            detailsText: 'Aufgeklappt siehst du, auf welcher Seite die Person war, welche Rechte sie hat, welchen Browser und welche Bildschirmgröße sie nutzt. Darunter stehen ihre letzten Aufrufe mit Zeitpunkt und Ergebnis.',
            pictureTitle: 'Bilder in Meldungen',
            pictureText: 'Wer eine Meldung schreibt, kann ein Bild der Seite mitschicken. Es ist freiwillig, wird nie von allein aufgenommen, und was darauf niemand sehen soll, wird vor dem Absenden übermalt. Aufgeklappt steht das Bild unter den Angaben zur Meldung.',
            pictureForwardText: 'Meldest du an einen Beacon weiter, wartet eine Meldung mit Bild, bis du sie weitergibst. Im Fenster „Was gesendet wird" kannst du weitere Stellen übermalen oder das Bild aus der Sendung nehmen. Ein weggelassenes Bild wird nie nachgereicht, und ein Schalter in den Beacon-Einstellungen schickt Meldungen mit Bild stattdessen sofort raus.',
            ackTitle: 'Erledigt und gelöscht',
            ackText: 'Erledigte Meldungen verschwinden aus der Liste, bleiben aber gespeichert. Gelöschte Meldungen sind endgültig weg. „Alle bestätigen" erledigt in einem Schritt alles Offene. Die Zahl an „Problemmeldungen" und an „Monitoring" in der Seitenleiste sinkt dabei sofort mit.',
            retentionText: 'Dreißig Tage nachdem eine Meldung als erledigt markiert wurde, wird sie samt Bild gelöscht. Eine Meldung, die niemand als erledigt markiert, bleibt liegen.',
            tip: 'Schau erst in die Details, bevor du eine Meldung erledigst - die letzten Aufrufe zeigen oft schon, woran es lag.',
        },
        adminLog: {
            title: 'Anwendungslog',
            subtitle: 'Das Log der Instanz, durchsuchbar und nach Stufe filterbar',
            whatIs: 'Wofür diese Seite da ist',
            whatIsText: 'Hier steht das Log der laufenden Instanz, ohne dass du auf den Server musst. '
                + 'Gesucht wird auf dem Server, nicht im Browser, damit auch Wochen an Zeilen in einem '
                + 'Wimpernschlag durchsucht sind.',
            consoleText: 'Console und Logdatei auf dem Server bekommen immer alles, unabhängig von '
                + 'dieser Seite. Das ist Absicht: der Ausfall, den eine Ablage in der Datenbank nicht '
                + 'abdecken kann, ist der Ausfall der Datenbank selbst.',
            switchOnTitle: 'Einschalten und aufbewahren',
            switchOnText: 'Unter Einstellungen wird festgelegt, ob überhaupt in die Datenbank '
                + 'geschrieben wird und ab welcher Stufe. Ohne das bleibt diese Seite leer.',
            retentionText: 'Die Aufbewahrung wird in Tagen angegeben und stündlich durchgesetzt. Je '
                + 'niedriger die Stufe, desto mehr Zeilen fallen an; DEBUG bei einer belebten Instanz '
                + 'sind zehntausende am Tag.',
            searchTitle: 'Suchen und filtern',
            searchText: 'Die Suche greift auf die Nachricht und den Namen des Loggers. Sie '
                + 'unterscheidet keine Groß- und Kleinschreibung.',
            levelsText: 'Die Stufen lassen sich einzeln zu- und abschalten. Ist nicht alles '
                + 'eingeschaltet, wird darauf hingewiesen, denn eine gefilterte Ansicht sieht aus wie '
                + 'eine ruhige.',
            gapsTitle: 'Lücken',
            gapsText: 'Fallen Zeilen schneller an, als sie geschrieben werden können, werden die '
                + 'ältesten verworfen und gezählt. Die Seite zeigt dann, wie viele. Vollständig sind '
                + 'sie weiterhin in der Logdatei auf dem Server.',
            privacyTitle: 'Was hier zu sehen ist',
            privacyText: 'Ein Log enthält Adressen, Namen und Kennungen von Menschen. Diese Seite ist '
                + 'deshalb der Instanzverwaltung vorbehalten. Wer sie öffnen darf, sieht mehr über die '
                + 'Nutzung der Instanz als jede andere Seite.',
            tip: 'Suchst du einem konkreten Vorfall nach, filtere zuerst auf WARN und ERROR und '
                + 'schalte die übrigen Stufen erst dazu, wenn du die Stelle gefunden hast.',
        },
        adminMailLog: {
            title: 'Mailprotokoll',
            subtitle: 'Was aus der Post geworden ist, und woran sie gerade steht',
            whatIs: 'Wofür diese Seite da ist',
            whatIsText: 'Ein Anbieter bestätigt beim Versand nur, dass er die Mail übernommen hat. '
                + 'Was danach passiert, entscheidet sich zwischen ihm und dem Empfängerserver. Diese '
                + 'Seite zeigt beides nebeneinander: was Ember losgeworden ist, und was die Anbieter '
                + 'darüber zurückgemeldet haben.',
            statesTitle: 'Die Zustände',
            statesText: '„Wartet" heißt, die Mail liegt in der Warteschlange. „In Zustellung" heißt, '
                + 'ein Arbeitsprozess hat sie gerade in der Hand. „Übergeben" heißt, ein Anbieter hat '
                + 'sie angenommen. „Gescheitert" heißt, jeder Anbieter der Liste hat sie abgelehnt.',
            deliveryText: 'Der Zustellstatus daneben kommt vom Anbieter selbst und zeigt, was danach '
                + 'geschah: zugestellt, weich abgewiesen, hart abgewiesen, blockiert. Er erscheint nur, '
                + 'wenn du beim Anbieter die Rückmeldeadresse eingetragen hast.',
            stuckTitle: 'Hängengebliebene Mails',
            stuckText: 'Steht eine Mail länger als zehn Minuten in der Zustellung, ist der '
                + 'Arbeitsprozess dabei abgebrochen. Solche Mails werden von selbst nicht erneut '
                + 'versucht und sind deshalb eigens gezählt.',
            requeueText: 'Sie stehen unter der Warnung einzeln aufgelistet. Über „Wieder einreihen" '
                + 'geht eine davon zurück in die Warteschlange, über „Alle wieder einreihen" alle '
                + 'zusammen. Hatte der Anbieter eine Mail schon angenommen, bevor der Prozess '
                + 'abbrach, kommt sie dadurch doppelt an, weshalb das niemand von selbst tut. Mails, '
                + 'die gerade wirklich versendet werden, bleiben unangetastet.',
            providersTitle: 'Anbieter heute',
            providersText: 'Zu jedem Anbieter steht, wie viel er heute versendet hat, wie viel er '
                + 'darf, und wie viele Mails gerade an ihm warten. Ist sein Tageslimit erreicht, '
                + 'übernimmt der nächste, und der Anbieter ist entsprechend gekennzeichnet.',
            poolTitle: 'Der Anteil der Wachen',
            poolText: 'Unter jedem Anbieter steht, wie viel die freigegebenen Wachen heute über ihn '
                + 'verschickt haben, gegen ihren Anteil am Tageslimit, und welche Wachen das waren. '
                + 'Der Rest des Tageslimits bleibt für die Mails der Instanz frei.',
            poolWarningText: 'Hat ein Anbieter kein Tageslimit, gibt es keinen Anteil, den er '
                + 'zurückhalten kann. Solange Wachen freigegeben sind, warnt die Seite dann. Trag '
                + 'beim Anbieter ein Tageslimit ein, damit der Instanz sicher etwas bleibt.',
            failedTitle: 'Fehlgeschlagene E-Mails',
            failedText: 'Ganz oben steht der Abschnitt „Fehlgeschlagene E-Mails". Er zeigt die Mails, die nicht '
                + 'angekommen sind und die noch niemand zur Kenntnis genommen hat. Gibt es keine, ist der '
                + 'Abschnitt gar nicht da.',
            failedKindsText: 'Fehlgeschlagen ist eine Mail, die Ember aufgegeben hat, oder die der Anbieter '
                + 'später als unzustellbar, blockiert oder Spam zurückgemeldet hat. Weich abgewiesene Mails '
                + 'zählen nicht, denn dort versucht es der Anbieter noch weiter.',
            failedInstanceText: 'Unter „Instanz" stehen die eigenen Mails der Instanz mit Empfänger, Betreff, '
                + 'Zeitpunkten und Grund. Hat der Anbieter etwas dazu gemeldet, steht es in der letzten Spalte. '
                + 'Sind es mehr als 25, lädt der Knopf darunter die nächsten nach.',
            failedReasonsText: 'Ember selbst gibt eine Mail auf, wenn kein Anbieter eingerichtet ist, keiner mehr '
                + 'übrig ist, der Anbieter sie abgelehnt hat, er nicht nutzbar ist oder alle Versuche aufgebraucht '
                + 'sind. Der Anbieter meldet zurück, dass die Adresse nicht existiert, der Empfänger blockiert hat '
                + 'oder die Mail als Spam markiert wurde. Bei älteren Mails steht „Grund nicht erfasst". Die ersten '
                + 'beiden Gründe gibt es nur bei Mails der Wachen. Mails der Instanz warten ohne Anbieter, bis einer '
                + 'eingerichtet ist.',
            failedStationsText: 'Unter „Wachen" steht pro Wache eine Zeile: wie viele Mails, aus welchen Gründen '
                + 'und in welchem Zeitraum. Empfänger und Betreff siehst du hier nie, denn wem eine Wache schreibt, '
                + 'ist ihre Sache. Die Wache selbst sieht ihre Mails vollständig auf ihrer eigenen Mailseite.',
            failedExampleTitle: 'So sieht der Abschnitt aus',
            acknowledgeTitle: 'Zur Kenntnis nehmen',
            acknowledgeText: '„Zur Kenntnis genommen" beendet die Warnung für eine Mail. Gelöscht wird nichts: Die '
                + 'Mail bleibt im Protokoll, bis sie nach 30 Tagen mit den anderen aufgeräumt wird. „Alle zur '
                + 'Kenntnis nehmen" erledigt die Mails der Instanz auf einmal.',
            acknowledgeUpToText: 'Bei einer Wache nimmt der Knopf in ihrer Zeile alle ihre Mails bis zum letzten '
                + 'Fehlschlag zur Kenntnis, den die Zeile zeigt. „Alle zur Kenntnis nehmen" reicht genauso nur bis '
                + 'zur neuesten Mail, die du siehst. Kommt in der Zwischenzeit ein neuer Fehlschlag dazu, bleibt '
                + 'er stehen. Auf der Mailseite der Wache ändert sich dabei nichts.',
            failedRequeueText: '„Erneut senden" steht nur bei Mails der Instanz, die Ember selbst aufgegeben hat. '
                + 'Die Mail geht dann zurück in die Warteschlange und beginnt wieder beim ersten Anbieter.',
            failedNoRequeueText: 'Hat der Anbieter eine Mail als unzustellbar, blockiert oder Spam gemeldet, gibt es '
                + 'den Knopf nicht: Die gleiche Mail an die gleiche Adresse würde wieder abgewiesen. Bei „Grund '
                + 'nicht erfasst" fehlt er ebenfalls.',
            badgeTitle: 'Die Zahlen in der Seitenleiste',
            badgeText: 'Die Zahl an „Mailprotokoll" zählt die fehlgeschlagenen Mails, die noch niemand zur '
                + 'Kenntnis genommen hat, die der Wachen eingeschlossen. Die Zahl an „Monitoring" zählt dazu das '
                + 'Fehlerprotokoll und die Problemmeldungen. So siehst du schon in der Liste aller Bereiche, ob '
                + 'dort etwas wartet.',
            badgeRefreshText: 'Beide Zahlen werden bei jedem Seitenwechsel in der Verwaltung neu gelesen. Nimmst '
                + 'du etwas zur Kenntnis, sinken sie sofort.',
            tip: 'Häufen sich weiche Abweisungen bei einem Anbieter, liegt das meist nicht an der '
                + 'Nachricht, sondern an seinem Absendeserver. Dann hilft ein weiterer Anbieter in '
                + 'der Liste mehr als ein weiterer Versuch.',
        },
        mailImport: {
            title: 'Post-Import',
            subtitle: 'Anhänge aus einem Postfach automatisch als Dokumente oder Rechnungen ablegen.',
            whatIs: 'Was macht der Post-Import?',
            whatIsText: 'Papier kommt als Mail: das Amt schickt die Bescheinigung als PDF, die Praxis die Untersuchung, der Ausrüster den Prüfbericht. Bisher wurde jede dieser Dateien von Hand geöffnet, heruntergeladen, umbenannt und wieder hochgeladen.',
            whatIsText2: 'Hier verbindest du ein Postfach einmal, sagst welchen Absendern du traust und welche Dateiarten du willst, und jeder Anhang, der durchkommt, wird von selbst ein Dokument. Der Text der Nachricht wird dabei nie gelesen, nie gespeichert und nie durchsucht: von einer Nachricht bleibt nur, wer sie geschickt hat, wie sie heißt und welche Dateien daran hingen.',
            mailboxTitle: 'Ein Postfach verbinden',
            mailboxText: 'Server, Port, Verschlüsselung, Benutzer, Kennwort und der Ordner, der beobachtet wird. Das Kennwort wird verschlüsselt gespeichert und nie wieder angezeigt. Ist auf der Instanz kein Schlüssel dafür hinterlegt, zeigt die Seite das an und lässt kein Postfach anlegen.',
            mailboxTestText: '„Verbindung testen" baut die Verbindung auf, listet die Ordner und sendet nichts. Der häufigste Fehler beim Einrichten ist ein Ordner, der anders heißt als man denkt, und genau das zeigt der Test.',
            mailboxIntervalText: 'Wie oft abgerufen wird, bestimmst du, aber nicht kürzer als der Betreiber erlaubt. Papier ist nicht eilig, und eine Viertelstunde zwischen Scan und Dokument merkt niemand. Mit „Jetzt abrufen" prüfst du sofort, was jeder nach der ersten Regel tut.',
            senderTitle: 'Erlaubte Absender',
            senderText: "Zwei Formen: eine einzelne Adresse, oder alle Adressen einer Domain als *{'@'}domain.de. Untergeordnete Domains sind nicht mitgemeint, die brauchen einen eigenen Eintrag. Eine Regel ohne Absender nimmt nichts an.",
            senderWarningText: 'Das ist die Grenze, die wirklich hält, also halte sie eng. Wer eine einzelne Adresse einträgt, ist besser geschützt als wer einer ganzen Domain traut. Ein Absender lässt sich aber fälschen: ohne weitere Prüfung entscheidet allein diese Liste, wer Dateien in die Ablage legen darf.',
            senderDkimText: 'Deshalb kannst du je Postfach die Absendersignatur prüfen lassen (DKIM). Ist das an, wird eine Nachricht nur angenommen, wenn sie eine gültige Signatur genau der Domain trägt, aus der sie zu kommen behauptet; alles andere wird abgelehnt und steht mit dem Grund im Protokoll. Das setzt voraus, dass deine Absender ihre Mail signieren, sonst lehnst du auch die gewöhnliche Post ab. Die Prüfung ist deshalb aus, bis du sie einschaltest.',
            ruleTitle: 'Regeln',
            ruleOrderText: 'Regeln sind geordnet und die erste passende nimmt die Nachricht, die anderen kommen nicht mehr dran. Ob eine Regel passt, entscheiden Absender, Betreff und Dateiname. Wer die PDFs und die Fotos desselben Absenders unterschiedlich ablegen will, trennt sie am Dateinamen.',
            ruleTargetText: 'Jede Regel legt entweder in die Dokumente oder in den Rechnungseingang der Finanzen ab. Zur Wahl steht, was die Wache eingeschaltet hat. Eine Regel für den Rechnungseingang macht aus jedem Anhang eine Rechnung im Eingang und gibt vor, ob es eine Eingangs- oder eine Ausgangsrechnung ist.',
            ruleFinanceText: 'Wer möchte, gibt der Regel auch ein Konto und eine Kategorie vor. Als Konto stehen nur Konten zur Wahl, deren Bücher du führst, als Kategorie nur die, die zur Art der Rechnung passen. Ist das Konto oder die Kategorie später archiviert oder entfernt, kommt die Rechnung ohne sie an. Tags, Verbergen und die Zuordnung über den Betreff gibt es nur für Dokumente.',
            ruleTypeText: 'Welche Dateiart ein Anhang ist, wird an seinem Inhalt erkannt und nicht am Namen. Eine Datei, die anders heißt als sie ist, wird abgelehnt. Eine Regel für den Rechnungseingang kann zusätzlich E-Rechnungen als XML annehmen (XRechnung): angenommen wird eine XML-Datei nur, wenn sie wirklich eine E-Rechnung ist. In die Dokumente gelangt XML nie.',
            ruleSizeText: 'Die Mindestgröße hält kleine Bilder heraus, sonst füllt sich die Ablage mit dem Wappen aus jeder Signatur. Nach oben gilt die Dateigrenze der Wache; ist der Speicher voll, steht das im Protokoll und es wird nichts halb abgelegt.',
            ruleActionText: 'Nach dem Ablegen kannst du die Nachricht liegen lassen, als gelesen markieren, markieren oder in einen Ordner verschieben. Löschen wird nicht angeboten: Verschieben tut dasselbe und lässt sich zurücknehmen.',
            memberTitle: 'Wem ein Dokument gehört',
            memberText: 'Meistens niemandem, und das ist der normale Fall: Post aus dem Büro lässt nicht erkennen, wen sie betrifft. Das Dokument landet in der Ablage der Wache, und wer mag, ordnet es später auf der Dokumentenseite einer Person zu.',
            memberSubjectText: 'Zu einer Person kommt ein Dokument nur über den Betreff, und nur wenn die Regel das ausdrücklich erlaubt. Das ist eine Vermutung über eine Zeile, die ein Mensch getippt hat: passt der Betreff auf zwei Personen, wird niemandem zugeordnet. Ein Dokument bei der falschen Person ist schlimmer als eines bei keiner.',
            logTitle: 'Das Protokoll',
            logText: 'Jede angesehene Nachricht steht dort mit dem Ergebnis, sichtbar für alle, die ihren Bereich einsehen dürfen, auch die, aus denen nichts übernommen wurde: Absender nicht erlaubt, keine Regel passt, Dateiart nicht erlaubt, zu groß, zu klein, kein Anhang, schon vorhanden. Wenn eine Regel scheinbar nichts tut, ist das die einzige Stelle, die es beantwortet. Steht dort „Bereich abgeschaltet“, legt die Regel in einen Bereich ab, den die Wache abgeschaltet hat: die Nachricht wartet und wird übernommen, sobald der Bereich wieder eingeschaltet ist.',
            logAccessText: 'Wer welche Einträge sieht, hängt am Bereich: Einträge von Regeln für die Dokumente sieht, wer Dokumente einsehen darf, Einträge von Regeln für den Rechnungseingang sieht, wer Bücher führt oder die Finanzen einrichtet. Eine Nachricht, die keine Regel genommen hat, gehört zu dem Bereich, in den die Regeln ihres Postfachs ablegen; legen die Regeln in beide ab, sehen ihn die Leser beider Bereiche. Eine Rechnung im Protokoll öffnest du direkt von dort.',
            logDuplicateText: 'Dieselbe Datei wird nicht zweimal abgelegt, auch wenn sie weitergeleitet erneut ankommt. Was lesbar im Protokoll steht, wird nach einem Jahr entfernt; woran eine Datei wiedererkannt wird, bleibt, damit eine später erneut zugestellte Mail kein zweites Dokument wird.',
            tip: 'Fang mit einer engen Regel an: eine Absenderadresse, PDF, als gelesen markieren. Wenn das läuft, erweitere sie. Und schau nach dem ersten „Jetzt abrufen" ins Protokoll, dort steht, was wirklich passiert ist.',
        },
        adminProblems: {
            title: 'Problemprotokoll',
            subtitle: 'Fehler, Warnungen und abgewiesene Anfragen einsehen.',
            whatIs: 'Was ist das Problemprotokoll?',
            whatIsText: 'Hier werden Fehler und Warnungen gesammelt, die im Hintergrund der Plattform aufgetreten sind, zum Beispiel wenn eine E-Mail nicht gesendet werden konnte. Die Einträge stehen in der Datenbank und bleiben über einen Neustart hinweg erhalten. Ein Eintrag wird gelöscht, wenn er länger nicht mehr aufgetreten ist, standardmäßig nach 30 Tagen.',
            listTitle: 'Einträge verstehen',
            listText: 'Jeder Eintrag zeigt die Stufe, wann er zuerst und zuletzt aufgetreten ist, wie oft und eine technische Nachricht. Oben wählst du zwischen „Fehler und Warnungen“ und „Ablehnungen“, darunter den Zustand (Offen, Erledigt, Stummgeschaltet, Alle) und bei Fehlern und Warnungen die Stufe.',
            resolveTitle: 'Erledigen, stummschalten, löschen',
            resolveText: 'Mit dem Haken markierst du einen Eintrag als erledigt. Tritt er danach wieder auf, ist er wieder offen und zeigt, wie oft er schon wiedergekommen ist. Mit der durchgestrichenen Glocke schaltest du einen Eintrag stumm: er zählt weiter mit, erscheint aber nie wieder unter Offen und wird nie von selbst an einen Beacon weitergegeben. Mit der Glocke hebst du die Stummschaltung auf, der Eintrag ist dann wieder offen.',
            deleteText: 'Mit dem Papierkorb löschst du einen Eintrag nach einer Rückfrage. Tritt das Problem wieder auf, wird es neu erfasst. „Alle erledigen“ erledigt alle offenen Einträge der gewählten Art und erscheint nur, solange keine Stufe gewählt ist.',
            countTitle: 'Die Zahl in der Seitenleiste',
            countText: 'Die Zahl an „Fehlerprotokoll“ zählt die offenen Fehler und Warnungen. Ablehnungen zählen nie mit. Nach dem Erledigen, Stummschalten oder Löschen sinkt sie sofort, und mit ihr die Zahl an „Monitoring“.',
            refusalsTitle: 'Ablehnungen',
            refusalsText: 'Eine Ablehnung ist eine Anfrage, die bewusst abgewiesen wurde, zum Beispiel weil ein Recht fehlte. Sie steht unter einem eigenen Schalter, die häufigsten oben. Eine Ablehnung, die oft auftritt, heißt meist, dass die Oberfläche etwas anbietet, das sie nicht anbieten sollte.',
            groupingTitle: 'Zusammenfassung',
            groupingText: 'Gleichartige Probleme werden zusammengefasst. Ein nicht gefundener Eintrag zählt pro Adresse der Anwendung, eine Ablehnung pro Adresse und Art, nicht pro Kennung: hundert gelöschte Termine sind ein Eintrag mit hundert Vorkommen. Die einzelnen Nachrichten und der Stacktrace stehen in den Details, der Stacktrace lässt sich dort mit „Stacktrace kopieren“ kopieren.',
            noiseTitle: 'Was nicht im Protokoll landet',
            noiseText: 'Jede aus dem Internet erreichbare Instanz wird nach Konfigurationsdateien und Verwaltungsseiten fremder Software abgeklopft. Adressen, die es hier nicht gibt, werden mit 404 beantwortet, aber nicht als Problem festgehalten. Anfragen ohne gültige Anmeldung werden ebenfalls nicht festgehalten.',
            contextTitle: 'Umgebende Logzeilen',
            contextText: 'Klappst du einen Eintrag auf, stehen unter den Details die Zeilen des Anwendungslogs um das Problem herum: aus demselben Thread, von 30 Sekunden davor bis 5 Sekunden danach, höchstens 50 Zeilen davor und 10 danach. Die Zeile des Problems selbst ist mit „Dieser Eintrag“ markiert. „Alle Threads“ zeigt alle Zeilen in diesem Zeitraum, und ist ein Eintrag mehrfach aufgetreten, wählst du über die Zeitpunkte eines der letzten fünf Vorkommen.',
            contextSource: 'Die Zeilen kommen aus dem gespeicherten Anwendungslog. Ist das Speichern in der Datenbank ausgeschaltet, steht dort ein Hinweis mit dem Link „Zu den Einstellungen“. Ist eine Zeile schon gelöscht oder liegt ihre Stufe unter der eingestellten, zeigt ein Hinweis das ebenfalls an, auch wenn nur die Zeile des Problems selbst fehlt.',
            beaconTitle: 'An einen Beacon senden',
            beaconText: 'Meldet die Instanz an einen Beacon, steht an jedem Fehler und jeder Warnung die Schaltfläche „An Beacon senden“, und links lassen sich Einträge ankreuzen und mit „Ausgewählte senden“ zusammen senden. Ablehnungen werden nie gesendet. Die umgebenden Logzeilen gehen nur mit, wenn du „Umgebende Logzeilen mitsenden“ ankreuzt oder die automatische Weitergabe dafür eingeschaltet ist. Was dabei ersetzt wird, steht in der Hilfe zum Beacon.',
            exampleTitle: 'So sieht die Seite aus',
            tip: 'Schalte stumm, was du kennst und nicht ändern kannst. Dann zeigt die Zahl in der Seitenleiste nur noch, was wirklich neu ist.',
        },
        adminSecurity: {
            title: 'Zwei-Faktor verwalten (Instanz)',
            subtitle: 'Instanzweite 2FA-Pflichten, 2FA-Reset und Audit-Protokoll.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Auf der Seite Einstellungen → Sicherheit legst du fest, welche Benutzertypen die Zwei-Faktor-Authentifizierung in jeder Wache der Instanz aktivieren müssen, kannst die 2FA eines beliebigen Kontos im Notfall zurücksetzen, und siehst das vollständige Audit-Protokoll aller 2FA-Aktionen.',
            policiesTitle: 'Instanzweite Pflicht je Benutzertyp',
            policiesText: 'Aktivierte Benutzertypen müssen 2FA einrichten - die Regel gilt in jeder Wache. Rollen-basierte Pflicht (Admin, Manager) wird zusätzlich automatisch angewandt.',
            resetTitle: '2FA eines Kontos zurücksetzen',
            resetText: 'Trage die Konto-ID ein und klick auf „2FA zurücksetzen". Alle Faktoren, vertrauten Geräte und Sitzungen werden entfernt, das betroffene Konto erhält eine E-Mail-Benachrichtigung und muss beim nächsten Login 2FA neu einrichten. Verifiziere die Identität persönlich, bevor du einen Reset durchführst.',
            auditTitle: 'Audit-Protokoll',
            auditText: 'Jede 2FA-bezogene Aktion (Einrichtung, Entfernen, Login-Bestätigung, Step-up, Backup-Code-Nutzung, Admin-Reset) wird mit Konto-ID, Auslöser, Zeit und Faktor erfasst. Du kannst nach Konto-ID filtern und seitenweise weiterblättern. Default-Aufbewahrung: 365 Tage.',
            tip: 'Aktiviere die Pflicht erst nach dem Roll-out-Hinweis an die Mitglieder - Anwender ohne 2FA werden andernfalls beim nächsten Login zur Einrichtung gezwungen.',
        },
        adminSecurityTokens: {
            title: 'Tokens & Sitzungen',
            subtitle: 'Längen und Gültigkeiten für Sitzungs-, Verifizierungs- und Passwort-Reset-Tokens.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Auf der Seite Tokens & Sitzungen steuerst du, wie lang neu erzeugte Tokens sind und wie lange sie gültig bleiben. Außerdem siehst du, ob der Server-seitige Token-Pepper konfiguriert ist.',
            fields: 'Die Felder',
            fieldsText: 'Token-Bytes: Anzahl an Zufallsbytes pro Token (16–256, Standard 32). Sitzungsdauer: wie lange ein Login gültig bleibt (5 bis 43200 Minuten, also bis zu 30 Tage; lange Sitzungen ersparen den Mitgliedern häufiges Anmelden). Verifizierungstoken / Passworttoken: wie lange ein Link aus einer E-Mail funktioniert (1–720 Stunden).',
            pepper: 'Token-Pepper',
            pepperText: 'Der Pepper ist ein Server-Geheimnis, das in den HMAC der gespeicherten Tokens einfließt. Ohne ihn könnte ein reiner Datenbank-Leak die Tokens wiederherstellen. Wenn er fehlt, kannst du hier einen sicheren Wert generieren - eine Rotation ist absichtlich nicht möglich, weil sie alle bestehenden Sitzungen ungültig macht. Änderungen werden erst nach einem Anwendungsneustart wirksam.',
            tip: 'Setze den Pepper einmal beim Aufsetzen der Instanz und sichere ihn an einer separaten Stelle (z.B. Passwort-Manager). Geht er verloren, sind alle gespeicherten Tokens (Sitzungen, Reset-Links) unbrauchbar.',
        },
        adminSecurityHibp: {
            title: 'Have I Been Pwned',
            subtitle: 'Externe Passwort-Leak-Prüfung beim Setzen und im Hintergrund.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'HIBP („Have I Been Pwned") prüft Passwörter gegen eine Datenbank kompromittierter Passwörter. Die Prüfung läuft sowohl beim Setzen eines neuen Passworts als auch periodisch nach dem Login. Es werden nur die ersten 5 Hex-Zeichen des SHA-1-Hashes an die API gesendet (k-Anonymität).',
            fields: 'Die Felder',
            fieldsText: 'Aktiviert: Schaltet beide Prüfungen ein. Endpunkt-URL: HIBP-Range-Endpunkt, muss mit Schrägstrich enden. Erneut prüfen nach: Wartezeit (1–365 Tage) bis dasselbe Passwort wieder geprüft wird. Timeout: HTTP-Timeout der Anfrage (1–30 Sekunden).',
            tip: 'Setze keinen niedrigen Timeout-Wert in Umgebungen mit instabiler Internet-Verbindung - sonst werden Passwörter still „durchgewinkt".',
        },
        adminSecuritySigningKeys: {
            title: 'Siegel-Schlüssel',
            subtitle: 'Prüfen, ob sich die Schlüssel zum Versiegeln öffnen lassen, und sie notfalls aufgeben.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Die Wachen versiegeln Dokumente mit eigenen Schlüsseln. Diese Schlüssel stellt eine Zertifizierungsstelle aus, die zu dieser Installation gehört. Ember speichert alle Schlüssel verschlüsselt, mit dem Schlüssel aus data/secrets/encryption.key oder storage.credentialEncryptionKey. Die Seite zeigt, ob sich die Schlüssel damit öffnen lassen.',
            lockedTitle: 'Wenn sich Schlüssel nicht öffnen lassen',
            lockedText: 'Geht die Datei encryption.key verloren, erzeugt Ember beim nächsten Start eine neue. Mit ihr lassen sich die alten Schlüssel nicht öffnen, und keine Wache kann mehr versiegeln. Die Seite listet dann jeden betroffenen Schlüssel mit Seriennummer und Fingerabdruck. Auch die Übersicht im Admin-Bereich zeigt eine rote Kachel.',
            recoverTitle: 'Schlüssel aufgeben',
            recoverText: 'Hole zuerst die alte Datei aus einem Backup zurück, wenn es eines gibt. Nach einem Neustart öffnen sich dann alle Schlüssel wieder. Geht das nicht, klick auf Schlüssel aufgeben, setze im Dialog das Häkchen und bestätige. Ember fragt dabei nach deinem zweiten Faktor. Beim nächsten Versiegeln bekommt jede Wache einen neuen Schlüssel, wo nötig von einer neuen Zertifizierungsstelle.',
            keepsText: 'Schon versiegelte Dokumente bleiben gültig. Die Zertifikate der alten Schlüssel und die letzte Sperrliste der alten Zertifizierungsstelle bleiben veröffentlicht, auch für die Prüfung auf /verify. Einen aufgegebenen Schlüssel kann aber niemand mehr sperren.',
            historyTitle: 'Bisher aufgegeben',
            historyText: 'Unten steht jedes Mal, an dem Schlüssel aufgegeben wurden: wann, von wem und wie viele.',
            sampleStation: 'Jugendfeuerwehr Musterstadt',
            sampleAdmin: 'Petra Schneider',
            tip: 'Ember gibt Schlüssel nie von selbst auf. Ein nur falsch eingetragener Schlüssel sieht genauso aus wie ein verlorener. Neue Schlüssel würden dann die Zertifizierungsstelle grundlos austauschen, und die Wachen zeigen einen neuen Fingerabdruck.',
        },
        adminTwoFactor: {
            title: 'Zwei-Faktor verwalten',
            subtitle: 'Das Audit-Protokoll für die Anmeldungen aller Konten.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Hier findest du das durchsuchbare Audit-Protokoll. Konfigurations-Parameter (TOTP, Backup-Codes, Pflicht je Benutzertyp, …) findest du unter Einstellungen → Sicherheit → 2FA.',
            reset: 'Konto zurücksetzen',
            resetText: 'Die zweiten Faktoren eines Kontos setzt du in der Kontenliste zurück. Öffne dort das Konto und klick auf „2FA zurücksetzen". Verifiziere die Identität persönlich, bevor du diesen Schritt ausführst.',
            audit: 'Audit-Protokoll',
            auditText: 'Jede 2FA-bezogene Aktion (Einrichtung, Entfernen, Login-Bestätigung, Step-up, Backup-Code-Nutzung, Admin-Reset, erstelltes Einmalpasswort) wird mit Konto, Auslöser, Zeit und Faktor erfasst. Filtere nach Konto und blättere seitenweise weiter. Default-Aufbewahrung: 365 Tage.',
            tip: 'Konten-Reset ist eine destruktive Operation und sollte nur nach Verifizierung der Identität durchgeführt werden.',
        },
        adminAccounts: {
            title: 'Konten',
            subtitle: 'Jedes Konto der Instanz, mit seinen Wachen und Anmeldewegen.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Hier siehst du alle Konten deiner Instanz. Zu jedem Konto steht da, zu welchen Wachen und Verbänden es gehört. Du siehst auch, ob es Administration der Instanz ist und wann es sich zuletzt angemeldet hat.',
            columnsText: 'Die Spalten Passwort, Passkeys und Zweiter Faktor zeigen, womit sich das Konto anmeldet. Steht beim Passwort „Einmalpasswort", wartet ein Einmalpasswort darauf, ersetzt zu werden.',
            confirmedText: 'Die Spalte „Adresse bestätigt" zeigt, ob die Person ihre E-Mail-Adresse schon bestätigt hat. Ein Konto ohne eigene Adresse hat dort keinen Wert, denn es kann nichts bestätigen.',
            howTo: 'Wie benutze ich das?',
            searchText: 'Tipp oben einen Teil des Namens, der Adresse oder des Benutzernamens ein. Die Liste zeigt dann nur passende Konten. Unter der Liste blätterst du mit „Zurück" und „Weiter" durch die Seiten.',
            openText: 'Klick auf eine Zeile, um das Konto zu öffnen. Dort siehst du alle Angaben und darunter die Aktionen.',
            filterTitle: 'Filtern und sortieren',
            filterText: 'Über die Spaltenköpfe filterst und sortierst du die Liste. Die Filter gelten für alle Konten der Instanz, nicht nur für die Seite, die du gerade siehst. Die Zahl unter der Liste zählt nur die Konten, die zum Filter passen.',
            sortText: 'Sortieren kannst du nach Name, letzter Anmeldung und Passkeys. Name und Benutzername haben keinen Filter, dafür ist die Suche oben da.',
            emptyText: 'Manche Filter bieten zusätzlich „Kein Wert (leer)" an. Bei Wachen und Verbänden findest du damit Konten, die nirgends dabei sind. Bei der letzten Anmeldung findest du Konten, die sich noch nie angemeldet haben. Bei „Adresse bestätigt" findest du Konten ohne eigene Adresse.',
            linkText: 'Die Adresse der Seite merkt sich die Filter. Ein Lesezeichen oder ein geteilter Link öffnet die Liste genau so gefiltert. Die Karte „Unbestätigte Konten" auf der Übersicht nutzt das und zeigt dir gleich alle Konten mit unbestätigter Adresse.',
            exampleTitle: 'So sieht die Liste aus',
            sampleSearch: 'weber',
            actionsTitle: 'Was du mit einem Konto tun kannst',
            setupMailText: 'Ist ein Konto noch nicht fertig, steht bei den Aktionen ganz oben ein eigener Knopf. Hat das Konto noch kein eigenes Passwort, heißt er „Einladung erneut senden". Die Person bekommt dann einen neuen Link, mit dem sie ein Passwort wählt.',
            confirmationMailText: 'Hat das Konto ein Passwort, aber die Adresse ist noch nicht bestätigt, heißt der Knopf „Bestätigungsmail erneut senden". Die Mail bringt einen neuen Link zum Bestätigen. Bei einem fertigen Konto gibt es den Knopf nicht.',
            setupMailOutcomeText: 'Danach steht oben, was passiert ist: Die Einladung ist verschickt, die Bestätigungsmail ist verschickt, oder die Adresse ist gleich als bestätigt markiert. Das Letzte passiert, wenn deine Instanz keine E-Mails senden kann.',
            oneTimePasswordText: '„Einmalpasswort erstellen" ersetzt das Passwort durch ein neues, das Ember auswürfelt. Das hilft, wenn eine Person keinen Link per Mail bekommen kann. Alle Sitzungen des Kontos enden, und beim ersten Anmelden wählt die Person ein eigenes Passwort.',
            resetText: '„2FA zurücksetzen" entfernt alle zweiten Faktoren, vertrauten Geräte und Sitzungen des Kontos. Beim nächsten Anmelden richtet die Person ihren zweiten Faktor neu ein.',
            retireText: '„Passwort stilllegen" schaltet die Anmeldung mit Passwort ab. Das geht nur, wenn sich das Konto schon einmal mit einem Passkey angemeldet hat.',
            sheetTitle: 'Die Zugangsdaten',
            sheetText: 'Nach dem Erstellen zeigt Ember die Zugangsdaten genau einmal. Du kannst sie kopieren oder drucken und der Person übergeben. Das Einmalpasswort gilt sieben Tage.',
            tip: 'Für dein eigenes Konto kannst du kein Einmalpasswort erstellen. Dein Passwort änderst du in deinen Kontoeinstellungen.',
        },
        adminSecurityTwoFactor: {
            title: 'Zwei-Faktor-Authentifizierung (Konfiguration)',
            subtitle: 'Globaler 2FA-Schalter, Schwellenwerte, Verschlüsselungsschlüssel, TOTP, Backup-Codes und WebAuthn.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Auf dieser Seite findest du alle 2FA-relevanten Einstellungen - der globale Schalter und die Schwellenwerte, der Verschlüsselungsschlüssel sowie die Detailparameter für TOTP, Backup-Codes und WebAuthn.',
            fields: 'Globaler Schalter & Schwellenwerte',
            fieldsText: 'Aktiviert: schaltet 2FA für die ganze Instanz ein. Step-Up Frische: maximales Alter einer 2FA-Bestätigung für sensible Aktionen (60–3600 s). Vertrauenswürdige Geräte: wie lange ein Gerät 2FA überspringen darf (1–30 Tage). Einrichtungsfrist: wie lange ein neuer Nutzer mit erzwungener 2FA Zeit zur Einrichtung hat (1–7 Tage).',
            secretKey: 'Verschlüsselungsschlüssel',
            secretKeyText: 'Der 32-Byte-Schlüssel verschlüsselt TOTP-Secrets und Backup-Codes in der Datenbank. Wenn 2FA aktiviert ist, weigert sich der Server in Produktion ohne diesen Schlüssel zu starten. Bei fehlendem Schlüssel kannst du hier einen sicheren Wert generieren. Eine Rotation ist absichtlich nicht möglich - sie würde alle bestehenden 2FA-Einrichtungen unbrauchbar machen. Änderungen werden erst nach einem Anwendungsneustart wirksam.',
            totp: 'TOTP',
            totpText: 'TOTP („Time-based One-Time Password") ist der Code aus einer Authenticator-App. Stellen: Länge des Codes (4–8, Standard 6). Periode: Gültigkeitsdauer eines Codes in Sekunden (15–60, Standard 30). Hash-Algorithmus: SHA1 (mit allen Apps kompatibel), SHA256 oder SHA512. Drift-Fenster: wie viele Perioden vor/nach jetzt akzeptiert werden (0–3, 1 ist üblich). Aussteller: Name in der Authenticator-App. Ändere diese Werte nicht im laufenden Betrieb - bereits eingerichtete Apps liefern sonst ungültige Codes.',
            backupCodes: 'Backup-Codes',
            backupCodesText: 'Backup-Codes sind einmal verwendbare Wiederherstellungscodes für den Fall, dass der primäre Faktor nicht verfügbar ist. Anzahl: wie viele Codes pro Einrichtung erzeugt werden (5–20, Standard 10). Mehr als 20 verleiten Nutzer dazu, sie unsicher zu speichern.',
            webauthn: 'WebAuthn / Passkeys',
            webauthnText: 'WebAuthn ist der Standard hinter Hardware-Sicherheitsschlüsseln (YubiKey etc.) und Passkeys; diese Einstellungen gelten für beide. Relying-Party-ID: Domäne der Anwendung - leer lassen für die automatische Ableitung aus der Basis-URL. Falsche Relying-Party-ID ist der häufigste Grund für „Schlüssel wird nicht akzeptiert". Relying-Party-Name: angezeigter Name im Browser-Dialog (leer = „Ember"). Attestation-Modus: „Keine" ist für die meisten Installationen richtig. Timeout: 10–300 Sekunden.',
            passkeys: 'Passkeys',
            passkeysText: 'Ein Passkey ist eine Anmeldung ohne Passwort: Das Gerät fragt nach Fingerabdruck, Gesicht oder der Geräte-PIN, '
                + 'und das war es. Passkeys nutzen dieselben WebAuthn-Einstellungen wie Sicherheitsschlüssel, sind aber ein erster Faktor: '
                + 'Sie starten eine Anmeldung, statt eine zu bestätigen. Das Passwort eines Kontos bleibt davon unberührt, bis das Mitglied '
                + 'es selbst abschaltet.',
            passkeysModesText: 'Die fünf Modi bauen aufeinander auf: „Aus" (keine Passkeys), „Optional" (funktionieren, werden aber niemandem '
                + 'vorgeschlagen), „Angeboten" (die Anmeldeseite bietet den Weg an und Mitglieder werden einmalig gefragt), „Bevorzugt" '
                + '(Konten mit erprobtem Passkey dürfen ihre Passwort-Anmeldung abschalten) und „Passwortlos" (neue Konten entstehen ganz '
                + 'ohne Passwort). Einen Zwang gibt es bewusst nicht: Wer mehr will, kombiniert „Bevorzugt" mit der 2FA-Pflicht. '
                + 'Für eine bestehende Instanz ist der Modus der letzte Schritt, nicht der erste: erst „Angeboten" eine Saison lang, dann '
                + '„Bevorzugt", dann „Passwortlos".',
            passkeysReadinessText: 'Der Bereitschaftsblock zeigt, woran Passkeys scheitern würden: eine auf localhost zurückgefallene Domäne '
                + 'schaltet sie wirksam ab, der passwortlose Modus bleibt verweigert, bis nachweislich eine E-Mail hinausging, und unter '
                + '„Angeboten" lässt sich der Modus nicht senken, solange Konten ohne Passkey nicht mehr hineinkommen. Der Bericht vor dem '
                + 'Umstellen zählt, wer sein Passwort behielte, wer noch keinen Passkey hält, wer nur über den QR-Code im Raum erreichbar '
                + 'ist und wer sich seit über einem Jahr nicht angemeldet hat.',
            tip: 'Wenn du 2FA in Produktion deaktivierst, bleiben die gespeicherten Faktoren erhalten - beim Wiederaktivieren funktionieren sie weiter.',
        },
        stationSecurity: {
            title: 'Zwei-Faktor verwalten (Wache)',
            subtitle: 'Pflicht je Benutzertyp für diese Wache, Mitgliederübersicht und 2FA-Reset.',
            whatIs: 'Was finde ich hier?',
            whatIsText: 'Auf der Seite Verwalten → Sicherheit kannst du als Wachen-Administrator festlegen, welche Benutzertypen 2FA aktivieren müssen, siehst den Status jedes Mitglieds und kannst im Notfall die 2FA-Einrichtung eines Mitglieds zurücksetzen.',
            policiesTitle: 'Pflicht je Benutzertyp',
            policiesText: 'Aktivierte Benutzertypen müssen 2FA einrichten. Die instanzweite Pflicht der Administration wird automatisch zusätzlich angewandt.',
            membersTitle: 'Mitgliederübersicht',
            membersText: 'Die Tabelle zeigt für jedes Mitglied den Benutzertyp und den Status: eingerichtet, optional oder „Pflicht - fehlt". So findest du Lücken bevor der Login geblockt wird.',
            resetTitle: '2FA eines Mitglieds zurücksetzen',
            resetText: 'Wenn ein Mitglied seinen Authenticator, Sicherheitsschlüssel und alle Wiederherstellungscodes verloren hat, klick auf „2FA zurücksetzen" in der Mitgliederzeile. Alle Faktoren, vertrauten Geräte und Sitzungen des Kontos werden entfernt, das Mitglied wird per E-Mail informiert und beim nächsten Login zur Neueinrichtung aufgefordert. Instanz-Administrator-Konten kannst du als Wachen-Admin nicht zurücksetzen.',
            tip: 'Erinnere Mitglieder rechtzeitig per Nachricht, bevor du die Pflicht für ihren Benutzertyp aktivierst. Verifiziere die Identität persönlich, bevor du einen Reset durchführst - der Reset hebt den gesamten 2FA-Schutz auf.',
        },
        adminStorage: {
            title: 'Speicher-Übersicht',
            subtitle: 'Speichernutzung und Kontingente aller Wachen verwalten.',
            overview: 'Was zeigt diese Seite?',
            overviewText: 'Die Speicher-Übersicht zeigt den gesamten Speicherverbrauch aller Wachen. Du siehst Diagramme, den Verbrauch pro Kategorie und den Status jeder Wache.',
            presetsTitle: 'Kontingent-Vorlagen',
            presetsText: 'Vorlagen buendeln alle Kontingent-Werte in ein wiederverwendbares Profil (z.B. Klein, Standard, Premium). Du kannst Vorlagen erstellen und auf mehrere Wachen gleichzeitig anwenden.',
            stationTableTitle: 'Wachen-Tabelle',
            stationTableText: 'Die Tabelle zeigt jede Wache mit einem farbigen Balken, der die Nutzung nach Kategorie aufschlüsselt. Du kannst sortieren, Kontingente zurücksetzen oder die Nutzung neu berechnen.',
            tip: 'Prüfe die Speichernutzung regelmäßig. Wenn Wachen über 80% liegen, erhalten die Verwalter eine Benachrichtigung.',
        },
        stationStorage: {
            title: 'Speicher',
            subtitle: 'Speichernutzung dieser Wache einsehen.',
            overview: 'Was zeigt diese Seite?',
            overviewText: 'Hier siehst du, wie viel Speicher deine Wache verbraucht - aufgeteilt nach Kategorien wie Wiki, Board-Anhänge, Bilder und Seiten.',
            categoriesTitle: 'Kategorien',
            categoriesText: 'Jede Kategorie hat ein eigenes Kontingent. Profilbilder werden nur erfasst, aber nicht auf das Kontingent angerechnet.',
            tip: 'Die Kontingente können nur von der Instanz-Administration geändert werden.',
        },
        adminStorageBackend: {
            title: 'Speicher-Backend der Instanz konfigurieren',
            subtitle: 'Konfiguration ändern oder Dateien instanz-weit umziehen.',
            put: {
                title: 'Konfiguration speichern',
                text: 'Mit Speichern ändert sich der Eintrag in der conf.yml. Dabei werden keine Dateien kopiert. Verwende das nur, wenn auf dem Zielsystem bereits dieselben Inhalte liegen.',
                warning: 'Wenn das Zielsystem leer ist und du nur speicherst, finden die Apps die alten Dateien nicht mehr. Im Zweifel immer Migrieren.',
            },
            migrate: {
                title: 'Dateien instanz-weit verschieben',
                text: 'Mit Migrieren werden alle Dateien, die ohne Override auf dem aktuellen Backend liegen, auf das neue Ziel kopiert. Schon vorhandene Dateien mit gleichem Hash werden übersprungen.',
                window: 'Waehrend der Verschiebung pausieren Uploads auf der gesamten Instanz und beantworten Anfragen mit 503. Lesen funktioniert weiterhin. Plane das wie eine Wartungsfenster ein.',
                overrides: 'Wachen mit eigenem Backend-Override sind nicht betroffen - ihre Dateien liegen ja schon woanders. Diese Wachen werden übersprungen.',
            },
            locks: {
                title: 'Was passiert mit gleichzeitigen Wachen-Migrationen?',
                text: 'Solange eine Wache gerade migriert, kannst du keine Instanz-Migration starten. Umgekehrt blockiert eine laufende Instanz-Migration alle Wachen-Migrationen. Die Buttons reagieren dann mit einem klaren Fehler.',
            },
            connections: {
                title: 'Verbindungen zu SFTP und SMB',
                text: 'Jeder SFTP- und SMB-Speicher bedient bis zu vier Anfragen gleichzeitig. Weitere Anfragen warten höchstens 10 Sekunden auf eine freie Verbindung, und jede Anfrage an den Server wartet höchstens 30 Sekunden auf eine Antwort. Wachen, die auf demselben Verbund-Speicher liegen, teilen sich diese Verbindungen.',
                outage: 'Reißt eine Verbindung ab, versucht Ember eine Anfrage, die sich gefahrlos wiederholen lässt, etwa das Lesen einer Datei, einmal auf einer neuen Verbindung. Klappt auch das nicht, sehen die Nutzer die Meldung, dass der Speicher gerade nicht erreichbar ist. Nach drei gescheiterten Verbindungsversuchen in Folge wartet Ember 30 Sekunden, bevor es wieder verbindet; der Test des Speichers versucht es trotzdem immer.',
            },
            tip: 'Zugangsdaten werden vor dem Schreiben in conf.yml verschlüsselt - also nicht im Klartext durch dein Dateisystem rotiert.',
        },
        adminStorageAudit: {
            title: 'Audit-Log für Speicher-Änderungen',
            subtitle: 'Wer hat wann was am Speicher verändert?',
            what: {
                title: 'Was steht hier?',
                text: 'Jede Konfigurationsänderung, jeder Probe-Test, jede Migration landet hier. Du kannst nach Wachen-UID und nach Zeitpunkt filtern.',
            },
        },
        stationStorageBackend: {
            title: 'Wo die Dateien meiner Wache liegen',
            subtitle: 'Standard der Instanz nutzen oder eigene Cloud wählen.',
            where: {
                title: 'Was passiert hier?',
                text: 'Standardmäßig liegen alle Dateien deiner Wache dort, wo die Instanz sie hinlegt - das nennen wir den Instanz-Standard. Wenn deine Wache ein eigenes S3, SMB oder SFTP hat, kannst du das hier eintragen. Sobald du übernommen hast, landen neue Uploads dort und die Instanz-Kontingente gelten für die Wache nicht mehr - sie zahlt ihren Speicher selbst.',
                types: 'S3 ist eine Cloud-Speicherart für Dateien (z. B. Amazon S3, Hetzner Object Storage oder rustfs). SMB ist eine Windows-Freigabe im Netzwerk. SFTP ist ein verschlüsselter Datei-Transfer per SSH. LOCAL bedeutet: zurück zum Instanz-Standard.',
            },
            probe: {
                title: 'Verbindung testen',
                text: 'Mit „Verbindung testen" probiert Ember einmalig, ob das eingetragene Backend erreichbar ist und die Zugangsdaten stimmen. Es werden dabei keine Dateien verschoben und nichts gespeichert - der Test ist ein reiner Trockenlauf. Erst wenn der Test grün ist, lohnt sich das Übernehmen.',
                live: '„Gespeicherten Speicher testen" oben bei der aktiven Konfiguration prüft das bereits gespeicherte Backend (also den aktuell aktiven Override). Nützlich, wenn du zu einem späteren Zeitpunkt sehen willst, ob die Verbindung noch steht.',
            },
            apply: {
                title: 'Speichern und übernehmen',
                text: '„Speichern und übernehmen" macht alles in einem Schritt: Ember testet das neue Backend, kopiert alle vorhandenen Dateien auf das neue Ziel und schaltet die Wache erst dann darauf um. Bricht der Test oder die Kopie ab, bleibt das alte Backend aktiv - du landest also nie in einem Zustand, in dem die Konfiguration auf ein neues Backend zeigt, die Dateien aber noch woanders liegen.',
                empty: 'Bei einer frischen Wache ohne Dateien ist das Übernehmen praktisch sofort fertig - es gibt nichts zu kopieren. Der Schritt heißt trotzdem „Übernehmen", damit der Ablauf immer gleich ist.',
                window: 'Während des Kopierens sind Schreibvorgänge auf dieser Wache kurzzeitig pausiert. Andere Wachen sind nicht betroffen. Plane größere Verschiebungen daher in eine ruhige Zeit ein. Schon vorhandene Dateien mit gleichem Inhalt werden übersprungen.',
                back: 'Wählst du LOCAL und übernimmst, wandern alle Dateien wieder zurück auf den Instanz-Standard und der Override wird entfernt.',
            },
            audit: {
                title: 'Wer hat was geändert?',
                text: 'Unten auf der Seite siehst du die letzten Änderungen am Speicher-Backend dieser Wache - wer hat getestet, wer hat übernommen, was abgelehnt wurde, und ob der Vorgang erfolgreich war. Auch Umzüge, die der Verband für die Wache angestoßen hat, stehen hier. Den genauen Grund eines fehlgeschlagenen Verbindungstests kennt nur das Protokoll der Instanz.',
            },
            tip: 'Zugangsdaten werden vor dem Speichern verschlüsselt. Auch nach dem Übernehmen siehst du sie aus Sicherheitsgründen nicht im Klartext - du musst sie beim nächsten Update neu eintragen, falls du sie ändern willst.',
        },
        adminApiStatusExample: {},
        adminProblemsExample: {},
        attendanceSessionMemberRow: {},
        boardsArchivedRow: {},
        boardsFederatedStationGroup: {},
        boardsKanbanBoard: {},
        boardsKanbanLanes: {},
        boardsLaneInProgress: {
        },
        boardsLaneOpen: {
        },
        boardsListCard: {},
        boardsSettingsLaneRow: {},
        eventDetailDate: {},
        eventNew: {},
        formsListRow: {},
        inventoryIntake: {
            title: 'Bestand aufnehmen',
            subtitle: 'Vorhandene Ausrüstung in einem Durchgang eintragen und zuweisen.',
            permissionText: 'Zum Eintragen brauchst du das Recht, Gegenstände anzulegen. Sollen die Stücke '
                + 'gleich jemandem gehören, brauchst du zusätzlich das Recht, Inventar zuzuweisen.',
            whatIs: 'Wofür ist die Seite?',
            whatIsText: 'Wenn eure Ausrüstung längst in den Spinden hängt, ist der Weg über einzelne Gegenstände '
                + 'zäh: anlegen, Größe wählen, Nummer tippen, Fenster schließen, zuweisen. Hier geht es andersherum, '
                + 'von der Mitgliederliste zu den Stücken: eine Zeile je Mitglied, einmal ausfüllen, einmal speichern.',
            notAMovementText: 'Die Aufnahme trägt nur ein, was ohnehin da ist. Sie startet keinen Vorgang und keinen '
                + 'Ablauf, denn übergeben wurde nichts.',
            whoTitle: 'Schritt 1: Wer kommt in die Liste',
            whoText: 'Alle Mitglieder, ein Mitgliedstyp oder eine Gruppe. Das ist nur der Anfang: einzelne Zeilen '
                + 'kannst du streichen, und wer fehlt, lässt sich unter der Tabelle nachtragen.',
            tableTitle: 'Schritt 2: Die Tabelle',
            tableText: 'Je Zeile trägst du Größe, Nummer und die eigenen Felder des Inventars ein. Eine Zeile ohne '
                + 'jede Angabe wird beim Speichern übersprungen, du musst also nichts vorher aufräumen.',
            askedForTitle: 'Gegenstände ohne Angaben',
            askedForText: 'Manche Ausrüstung hat weder Größe noch Nummer, und das Inventar führt vielleicht auch '
                + 'keine eigenen Felder. Dann bleibt in der Zeile nichts zum Ausfüllen, und eine leere Zeile wird '
                + 'beim Speichern übersprungen. Setze in solchen Fällen den Haken in der Spalte "Aufnehmen": der '
                + 'Gegenstand wird dann leer angelegt und dem Mitglied zugewiesen. Zeilen, in denen etwas steht, '
                + 'brauchen den Haken nicht.',
            sortTitle: 'Reihenfolge der Namen',
            sortText: 'In der Kopfzeile der Mitgliederspalte stehen "Vorname" und "Nachname". Ein Klick sortiert die '
                + 'Tabelle danach, ein zweiter dreht die Richtung um. So liegt die Tabelle in derselben Reihenfolge '
                + 'wie die Liste, die du danebenliegen hast.',
            bulkTitle: 'Größe für alle',
            bulkText: 'Über der Tabelle wählst du eine Größe und schreibst sie mit einem Klick in jede Zeile, die '
                + 'noch keine hat. Bei dreißig gleichen Jacken ist das der ganze Vorgang.',
            saveTitle: 'Schritt 3: Speichern',
            saveText: 'Ein Klick legt alle Stücke an und weist jedes dem Mitglied seiner Zeile zu. Stimmt eine Zeile '
                + 'nicht, etwa weil eine Nummer schon vergeben ist, wird nichts eingetragen und die Meldung nennt die '
                + 'Zeile.',
            tip: 'Nummern sind freiwillig. Ohne Nummer landet das Stück genauso in der Liste, es lässt sich nur nicht '
                + 'über die Nummer suchen.',
        },
        inventoryAssignHelp: {
            title: 'Items zuweisen',
            subtitle: 'Items an Mitglieder ausgeben und wieder zurücknehmen.',
            whoCanAssignTitle: 'Wer kann zuweisen?',
            whoCanAssignPart1: 'Die Zuweisungs-Seite ist nur für Mitglieder mit der Berechtigung',
            whoCanAssignEm: 'Inventar zuweisen',
            whoCanAssignPart2: 'sichtbar. Diese Berechtigung ist standardmäßig für alle Rollen aus, damit die Verantwortung explizit beim Stationsbesitzer liegt.',
            flowTitle: 'Ablauf',
            flowPart1: 'Wähle ein Mitglied aus, dann scanne das Item, das du übergibst: die Zuweisung wird '
                + 'direkt gespeichert. Scannst du dasselbe Item erneut, während dasselbe Mitglied gewählt '
                + 'ist, wird es zurückgenommen. Gehört das Item bereits jemand anderem, wird nicht '
                + 'stillschweigend umgewiesen: Ember fragt nach und nennt den bisherigen Träger.',
            flowPart2: 'Ein Item kann gleichzeitig nur an einem Ort sein: Sobald du es einem Mitglied gibst, verliert es seine Lagerplatz-Zuordnung. Stellst du es zurück ins Lager, wird die Zuweisung beim Mitglied beendet.',
            plannedTitle: 'Jetzt aushändigen oder Ausgabe planen',
            plannedPart1: 'Über dem Scanfeld steht, was ein Scan bewirken soll. „Jetzt aushändigen" ist der '
                + 'Normalfall am Tresen: das Teil wechselt sofort den Besitzer.',
            plannedPart2: '„Ausgabe planen" legt stattdessen einen Vorgang an. Das Teil bleibt im Lager, ist für '
                + 'das Mitglied vorgemerkt und wird niemandem sonst gegeben; die Übergabe wird später in den '
                + 'Vorgängen bestätigt. Die Auswahl gilt für jeden folgenden Scan, bis du sie änderst.',
            tip: 'Der Schnellmodus ist für Schichten mit vielen Items in Folge gedacht - du gibst immer nur ein Mitglied an, scannst danach mehrere Items hintereinander.',
        },
        inventoryCheckContainerHelp: {
            title: 'Behälter-Prüfung',
            subtitle: 'Prüfen, was sich tatsächlich in einem Behälter befindet.',
            purposeTitle: 'Wozu ist das gut?',
            purposePart1: 'Bei einer Behälter-Prüfung wählst du einen Lagerbehälter aus und scannst alle Items, die tatsächlich darin liegen. Fehlt etwas oder taucht etwas auf, das laut System anderswo sein sollte, wird das im Ergebnis markiert.',
            purposePart2: 'Enthält der Behälter weitere Behälter, kannst du die Prüfung wahlweise nur auf die direkte Ebene beschränken oder den gesamten Behälter samt Unterbehältern abdecken.',
            tip: 'Behälter-Prüfungen werden aktuell vorbereitet und stehen mit einem nachfolgenden Update zur Verfügung. Die Mitglieder-Prüfung steht jetzt schon zur Verfügung.',
        },
        inventoryCheckMemberConfirmed: {
        },
        inventoryCheckResultCard: {},
        inventoryContainerDetailHelp: {
            title: 'Behälter-Details',
            subtitle: 'Inhalt, Position und Verlauf eines Behälters.',
            pageTitle: 'Was zeigt diese Seite?',
            pageText1: 'Oben siehst du den Pfad vom Wurzel-Behälter bis hierher - z. B. "Lager A / Schrank 2 / Kiste 7". Jede Stufe ist anklickbar, sodass du die übergeordneten Behälter direkt aufrufen kannst.',
            pageText2: 'Im Bereich "Inhalt" werden die Behälter, die direkt in diesem liegen, und die Items, die diesem Behälter zugeordnet sind, aufgelistet. Mit dem Schalter "Verschachtelt anzeigen" bekommst du zusätzlich alle Items aus untergeordneten Behältern eingeblendet.',
            editTitle: 'Bearbeiten und Löschen',
            editText: 'Über "Bearbeiten" lassen sich Name, Typ, übergeordneter Behälter, interner Code und Beschreibung anpassen. Beim Löschen werden untergeordnete Behälter zu Wurzelelementen und enthaltene Items verlieren nur ihre Lagerzuordnung - die Items selbst bleiben erhalten.',
            historyTitle: 'Verlauf',
            historyText: 'Jede Änderung (Erstellung, Umbenennung, Umzug, Löschung) wird im Verlauf protokolliert, damit nachvollziehbar bleibt, wer wann was angepasst hat.',
        },
        inventoryDetailAllItemsRow: {},
        inventoryExchangeRow: {},
        inventoryLendingRequestItem: {},
        inventoryManageCard: {},
        inventoryMemberGroup: {},
        inventoryMemberItem: {},
        inventoryRequirementsRow: {},
        inventoryStorageHelp: {
            title: 'Lager',
            subtitle: 'Räume, Schränke, Schubladen und Kisten verwalten.',
            purposeTitle: 'Wozu ist das gut?',
            purposeText1: 'Hier baust du eine Karte deiner Lagerräume auf: ein Raum kann mehrere Schränke enthalten, ein Schrank mehrere Schubladen, eine Schublade mehrere Kisten - alles so tief verschachtelt, wie du es brauchst.',
            purposeText2: 'Items aus deinem Inventar werden in Behältern abgelegt. So weißt du jederzeit, wo eine Sache hingehört, und kannst sie per Scan wiederfinden.',
            createTitle: 'Neuen Behälter anlegen',
            createText: 'Klicke oben rechts auf "Neuer Behälter". Vergib einen Namen, wähle optional einen Typ (Raum, Schrank, Kiste, …) und ordne den Behälter optional einem übergeordneten Behälter zu. Wenn der Behälter scannbar sein soll, gibst du einen internen Code ein, der auf einem Etikett aufgeklebt werden kann.',
            addItemsTitle: 'Gegenstände in einen Behälter legen',
            addItemsText: 'Öffne einen Behälter und klicke auf "Gegenstände hinzufügen". Im Dialog kannst du Gegenstände per Barcode scannen oder über das Suchfeld anhand von Name oder Code finden, mehrere auswählen und alle zusammen in den Behälter legen.',
            addItemsTip: 'Mit dem Schalter "Nur Gegenstände ohne Lagerplatz" blendest du alles aus, was schon in einem Behälter liegt - praktisch beim Einräumen neuer Sachen.',
            scanTitle: 'Suchen & Scannen',
            scanText: 'Über das Suchfeld findest du Behälter anhand von Name, Beschreibung oder Code. Mit dem Scan-Feld öffnet ein Scan-Treffer direkt die Detailseite des passenden Behälters.',
            scanTip: 'Der interne Code teilt sich den Nummernraum mit Item-Codes. Jeder Code in einer Station ist eindeutig - Items und Behälter dürfen sich keinen Code teilen.',
        },
        knowledgeEditorToolbar: {},
        knowledgeEditorToolbarFormatting: {
        },
        knowledgeEditorToolbarMedia: {
        },
        knowledgeEditorToolbarRow: {},
        knowledgeEditorToolbarStructure: {
        },
        manageMembersConfigFieldRow: {},
        manageModulesToggleRow: {},
        pagePollsAnalyticsHelp: {},
        protocolEvaluationComparison: {},
        quizTestDetailFrozenQuestion: {
        },
        quizTestDetailFrozenQuestions: {
        },
        quizTestListCard: {},
        sample: {
            people: {
                maxMustermann: 'Max Mustermann',
                erikaMusterfrau: 'Erika Musterfrau',
                erikaMuster: 'Erika Muster',
                annaSchmidt: 'Anna Schmidt',
                janSchmidt: 'Jan Schmidt',
                lisaWeber: 'Lisa Weber',
                lisaBeispiel: 'Lisa Beispiel',
                lisaSchmidt: 'Lisa Schmidt',
                tomMuster: 'Tom Muster',
                tomMueller: 'Tom Müller',
                lenaMustermann: 'Lena Mustermann',
                timMustermann: 'Tim Mustermann',
                petraMustermann: 'Petra Mustermann',
                annaSample: 'Anna Sample',
                bertBeispiel: 'Bert Beispiel',
                claraDemo: 'Clara Demo',
                janMueller: 'Jan Müller',
                saraKlein: 'Sara Klein',
                maxMueller: 'Max Müller',
                lenaMuellerPlain: 'Lena Mueller',
                lenaMueller: 'Lena Müller',
                maxBauer: 'Max Bauer',
                jonasWeber: 'Jonas Weber',
                maxMaier: 'Max Maier',
            },
            stations: {
                dlrgMusterstadt: 'DLRG Musterstadt',
                dlrgBeispielburg: 'DLRG Beispielburg',
                dlrgNeustadt: 'DLRG Neustadt',
                dlrgAltstadt: 'DLRG Altstadt',
                dlrgWesthafen: 'DLRG Westhafen',
                jfMusterstadt: 'JF Musterstadt',
                jfBeispieldorf: 'JF Beispieldorf',
                jfAltenburg: 'JF Altenburg',
                north: 'Wache Nord',
                jfMusterstadtText: 'Jugendfeuerwehr im Herzen von Musterstadt',
                jfBeispieldorfText: 'Freiwillige Feuerwehr Beispieldorf',
                connectedSince: 'Verbunden seit 1. März 2026 · Protokollversion v1',
                germany: 'Deutschland (DE)',
            },
            rules: {
                juleica: 'JuLeiCa',
                juleicaEnd: 'JuLeiCa Ablaufdatum',
            },
            groups: {
                beginners: 'Anfänger',
                advancedPlural: 'Fortgeschrittene',
                advanced: 'Fortgeschritten',
                supervisors: 'Betreuer',
                member: 'Mitglied',
                team: 'Team',
                competitionGroup: 'Wettkampfgruppe',
                youthGroup: 'Jugendgruppe',
                firstAiders: 'Ersthelfer',
                drivers: 'Fahrer',
                levels: 'Ausbildungsstufen',
            },
            equipment: {
                helmets: 'Helme',
                helmet: 'Helm',
                jackets: 'Jacken',
                jacket: 'Jacke',
                boots: 'Stiefel',
                trousers: 'Bundhose',
                heavyTrousers: 'Bundhose schwer',
                lifebuoysThree: 'Rettungsring (3×)',
                exchangeRequested: 'Tausch angefordert',
                helmetTooSmall: 'Helm passt nicht mehr',
                oldPieceTakenBack: 'Altes Teil zurückgenommen',
                bootTorn: 'Alter Stiefel gerissen',
                helmetTorn: 'Alter Helm gerissen',
                helmetNumber12: 'Helme - Helm #12',
                oneMissing: '(1 fehlt)',
            },
            events: {
                practiceEvening: 'Übungsabend',
                regularPracticeEvening: 'Regulärer Übungsabend',
                youthService: 'Jugenddienst',
                competition: 'Wettkampf',
                competitionPrep: 'Wettkampf Vorbereitung',
                competitionPrepText: 'Vorbereitung auf den Kreiswettkampf. Bitte pünktlich erscheinen.',
                firstAidCourse: 'Erste-Hilfe-Kurs',
                standardPractice: 'Standard-Übung',
                mondayStart: 'Montag, 25.05.2026, 14:00',
                mondayEnd: 'Montag, 25.05.2026, 17:00',
                saturday: 'Samstag, 25.05.2026',
                tuesday: 'Dienstag, 19.05.2026',
                untilFirstEvening: 'Alle Schritte bis zum ersten Übungsabend.',
            },
            forms: {
                survey: 'Zufriedenheitsumfrage',
                surveyIntro: 'Wie gefällt dir unsere Jugendfeuerwehr? Bitte beantworte alle Fragen ehrlich.',
                likedLately: 'Was hat dir zuletzt besonders gut gefallen?',
                satisfaction: 'Wie zufrieden bist du insgesamt?',
                likedMost: 'Was gefällt dir am besten?',
                ownWords: 'Schreib es einfach mit deinen eigenen Worten.',
                trainingRating: 'Wie gefällt dir das Training?',
                ratingType: 'Bewertung (1–5)',
                likedTraining: 'Was hat dir besonders gut gefallen?',
                freeText: 'Freitext',
                nextTopics: 'Welche Themen soll das nächste Training behandeln?',
                multipleChoice: 'Multiple Choice',
            },
            protocol: {
                jugendflamme1: 'Jugendflamme Stufe 1',
                emergencyCall: 'Notruf',
                knots: 'Knoten und Stiche',
                knotsShort: 'Knoten',
                hoses: 'Schläuche',
                hosesPlain: 'Schlauche',
                fiveW: '5 W-Fragen nennen',
                number112: 'Notrufnummer 112',
                number110: 'Notrufnummer 110',
                fiveWPoints: '5 W-Fragen (5P) - Wo?, Was?, Wie viele?, Wer?, Warten?',
                numbersPoints: 'Notrufnummern (3P) - 112, 110, 116117',
                bronzeBadge: 'Leistungsabzeichen Bronze',
                clasp: 'Leistungsspange',
                jugendflamme1Text: 'Prüfung für die erste Stufe der Jugendflamme',
                basicKnots: 'Pflichtknoten',
                advancedKnots: 'Zusatzaufgabe',
                bowline: 'Palstek',
                rollOutHose: 'Schlauch ausrollen',
                coupleHoses: 'Schläuche kuppeln',
                runSpringDay: '12.04.2025',
                clove: 'Mastwurf',
                sheetBend: 'Schotenstich',
                points: '{points}P',
                pointsOfSpaced: '{points} / {total} P',
                runSpring: 'Jugendflamme Stufe 1 - Frühjahr 2025',
                runSpringPlain: 'Jugendflamme Stufe 1 - Fruehjahr 2025',
                runSpringDate: 'Jugendflamme Stufe 1, 12.04.2025',
                runStage2: 'Jugendflamme Stufe 2 - Herbst 2024',
                runStage2Date: 'Jugendflamme Stufe 2, 05.11.2024',
                runClasp: 'Leistungsspange - Herbst 2024',
                runClaspDate: 'Leistungsspange, 18.10.2024',
                evaluationRun: 'Jugendflamme Stufe 1 - 12.04.2025',
            },
            quiz: {
                fireBasics: 'Brandschutz Grundlagen',
                fireBasicsText: 'Alles rund um den Brandschutz',
                firstAid: 'Erste Hilfe',
                firstAidText: 'Erste-Hilfe-Wissen abfragen',
                breathingBasics: 'Grundlagen Atemschutz',
                basicKnowledge: 'Grundwissen',
                basics: 'Grundlagen',
                equipment: 'Ausrüstung',
                trueFalse: 'Wahr/Falsch',
                random: 'Zufällig',
                water: 'Wasser',
                petrol: 'Benzin',
                foam: 'Schaum',
                answer: 'Antwort:',
                questionCount: '{count} Fragen',
                catalogCount: '42 Fragen in 5 Kategorien',
                section: 'Abschnitt {number}',
                catalog: 'Katalog: {name}',
                ruleChanged: 'Die Antwort stimmt so nicht mehr, seit 2024 gilt eine neue Regel.',
                commentMeta: 'Nora • 12.03.2026 18:40',
                hoseDifference: 'Was ist der Unterschied zwischen Saug- und Druckschlauch?',
                emergencyNumberGermany: 'Welche Notrufnummer gilt in Deutschland?',
                whichGas: 'Welches Gas atmen wir ein?',
                fireNumber: 'Welche Notrufnummer ist für die Feuerwehr?',
                explainHoses: 'Erkläre den Unterschied zwischen Saug- und Druckschlauch.',
                hosesAnswer: 'Der Saugschlauch ist formstabil, der Druckschlauch nicht.',
                fireNumberShort: 'Welche Nummer hat die Feuerwehr?',
                importTypeMismatch: 'Die Antworten passen nicht zu einer Frage vom Typ ORDERING',
                importUnknownType: 'SORTIEREN ist kein Fragetyp, den Ember kennt',
            },
            attendance: {
                roundExact: 'Exakt (2 Dezimalstellen)',
                roundHalf: 'Gerundet (0.5h)',
                roundUp: 'Aufgerundet (volle Stunde)',
                week: 'Woche',
                month: 'Monat',
                year: 'Jahr',
                june: 'Juni',
            },
            boards: {
                planning: 'Planung',
                maintenance: 'Wartung',
                urgent: 'Dringend',
                training: 'Ausbildung',
                operation: 'Einsatz',
                labels: 'Labels',
                boardName: 'Dienstplanung',
                done: 'Erledigt',
                backlog: 'Backlog',
                orderHoses: 'Schläuche bestellen',
                sortHelmets: 'Helme sortieren',
            },
            checklist: {
                briefing: 'Briefing',
                signature: 'Unterschrift',
                safetyBriefing: 'Sicherheitsbriefing 2026',
                safetyBriefingText: 'Pflichtschulung für alle Aktiven.',
                lastRefreshed: 'Zuletzt aufgefrischt: 14.06.2026 18:00',
                breathingExercise: 'Atemschutz-Übung Q3',
                notRefreshed: 'Noch nicht aufgefrischt',
                members: '{count} Mitglieder',
                columns: '{count} Spalten',
            },
            inventory: {
                lendingQuestion: 'Werden die Ringe in gutem Zustand zurückgegeben?',
                lendingAnswer: 'Ja, wir passen gut auf die Ausrüstung auf.',
            },
            members: {
                firstName: 'Vorname',
                firstNames: 'Max, Anna, Lisa',
                lastName: 'Nachname',
                lastNames: 'Mustermann, Schmidt, Weber',
                notes: 'Notizen',
                noteValues: 'Anfänger, keine, -',
                teamFirstNames: 'Lisa, Tom, Sarah',
                teamLastNames: 'Weber, Fischer, Braun',
                email: 'E-Mail',
                membersFile: 'mitglieder.csv',
                teamFile: 'team.csv',
                waitingList: 'Warteliste 2026',
                age: 'Alter',
                experience: 'Erfahrung',
                experienceOptions: 'Anfänger, Fortgeschritten',
                ageReference: '[Alter]',
                ageDoubled: '[Alter] * 2',
                ageConditional: '[Alter] > 8 ? [Alter] * 2 : [Alter]',
                waitDaysField: '[wartezeit_tage]',
                birthdayAgeField: '[alter_Geburtstag]',
                phoneNumber: 'Telefonnummer',
            },
            news: {
                title: 'Dienstplanänderung Mai',
                markdown: 'Ab dem 20. Mai gilt ein **neuer Dienstplan**. Bitte prüft eure Einteilungen. ## Änderungen - Dienstag: Beginn um 18:30 statt 18:00 - Freitag: entfällt bis auf Weiteres',
                lead: 'Ab dem 20. Mai gilt ein',
                plan: 'neuer Dienstplan',
                check: '. Bitte prüft eure Einteilungen.',
                changes: 'Änderungen',
                tuesday: 'Dienstag: Beginn um 18:30 statt 18:00',
                friday: 'Freitag: entfällt bis auf Weiteres',
                attachmentName: 'Protokoll_Mai.pdf',
                attachmentLabel: 'Protokoll der Sitzung',
                detailTitle: 'Gemeinsame Übung am Samstag',
            },
            profile: {
                summerHoliday: 'Sommerurlaub',
                classTrip: 'Klassenfahrt',
                sick: 'Krank',
            },
            admin: {
                applicationReason: 'Wir möchten unsere Wache digital verwalten.',
                duplicateApplication: 'Doppelter Antrag',
                minimum: 'Min',
                maximum: 'Max',
                stacktrace: 'Stacktrace',
            },
            knowledge: {
                basics: 'Grundlagen',
                basicKnowledge: 'Basiswissen',
                equipment: 'Ausrüstung',
                equipmentText: 'PSA & Geräte',
                welcome: 'Willkommen',
                home: 'Startseite',
                ownFile: 'Eigene Datei',
                psaBasics: 'Grundlagen PSA',
                protectiveGear: 'Schutzausrüstung',
                protectiveGearExplained: 'Schutzausrüstung erklärt',
                knotCraft: 'Knotenkunde',
                knotsAndHitches: 'Knoten & Stiche',
                heightRescue: 'Einsatzhinweise Höhenrettung',
                heightRescueText: 'Ablauf und Ausrüstung für den Höhenrettungseinsatz.',
                firstAidBasics: 'Grundlagen der Ersten Hilfe',
                markdown: 'Markdown',
                youtube: 'YouTube',
                changedBy: 'Zuletzt geändert: 12. Mai 2026 · Max Mustermann',
                edit: 'Bearbeiten',
                whatIsFirstAid: 'Was ist Erste Hilfe?',
                firstAidText: 'Erste Hilfe bedeutet, einer verletzten oder erkrankten Person sofort zu helfen - noch bevor der Rettungsdienst eintrifft. Das kann Leben retten.',
                callEmergency: 'Notruf absetzen (112)',
                recoveryPosition: 'Stabile Seitenlage bei Bewusstlosigkeit',
                chestCompressions: 'Herzdruckmassage bei Herzstillstand',
                presentationFile: 'Schulung-Brandschutz.pptx',
                presentation: 'Präsentation',
                present: 'Präsentieren',
                downloadOriginal: 'Original herunterladen',
                converting: 'Die Datei wird in ein PDF umgewandelt...',
                tryEditor: 'Probiere den Editor direkt hier aus - du kannst den Text bearbeiten, formatieren und die Werkzeugleiste testen.',
                version: 'Version {number}',
                version4Meta: '12. Mai 2026 · Max Mustermann',
                version3Meta: '8. Mai 2026 · Anna Beispiel',
                version2Meta: '3. Mai 2026 · Max Mustermann',
                diffRemoved: '- Erste Hilfe bedeutet sofortige Hilfe zu leisten.',
                diffAdded: '+ Erste Hilfe bedeutet, einer verletzten Person sofort zu helfen.',
                diffKept: 'Das kann Leben retten.',
            },
        },
}
