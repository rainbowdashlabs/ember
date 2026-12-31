# Änderungsprotokoll

## v26.29.1

Beschaffungen lassen sich auf Vorrat anlegen, mehrere Größen auf einmal, und eine Rechnung lässt sich mehreren Beschaffungen zuordnen. Anwesenheiten behalten die Namen ausgetretener Mitglieder. Mitgliederlisten filtern nach denselben Regeln, die Gruppen und Tags füllen, und private Tags können auf anderen privaten Tags aufbauen. Werte vieler Mitglieder lassen sich gemeinsam in der Mitgliederliste bearbeiten oder über den Namen importieren, auch von denen, die ein Feld betreuen.

### Neue Funktionen

- **Werte vieler Mitglieder in der Liste bearbeiten.** „Werte bearbeiten“ macht aus der Mitgliederliste eine Tabelle mit Eingabefeldern, und alle Änderungen werden zusammen gespeichert. Ein Wert lässt sich für mehrere angekreuzte Mitglieder auf einmal setzen, und Enter springt in derselben Spalte zur nächsten Person. Ein Wert, der nicht passt oder den inzwischen jemand anderes geändert hat, bleibt mit dem Grund markiert, die übrigen werden gespeichert. Wer nur ein Feld mit Bearbeiten betreut, bekommt Eingabefelder nur für dieses Feld. Auf dem Handy wird ein Feld nach dem anderen in einer Liste der Namen ausgefüllt. Beim Speichern für mehrere Mitglieder kommt eine Benachrichtigung statt einer je Mitglied, bei großen Mengen eine je hundert Mitglieder.
- **Werte in bestehende Mitglieder importieren.** Eine Liste mit einem Namen pro Zeile füllt Felder, Eintrittsdaten und Gruppen von Mitgliedern, die schon in der Organisation sind, und legt niemanden an. Namen dürfen anders geordnet sein oder nur teilweise dastehen, etwa „Müller, Hans“ oder „H. Müller“. Zeilen, die nur teilweise oder auf mehrere Mitglieder passen, werden in der Vorschau von Hand zugeordnet. Die Vorschau zeigt bei jedem Feld den alten und den neuen Wert, und vorhandene Antworten bleiben erhalten, solange Überschreiben nicht eingeschaltet ist. Der Import öffnet sich aus der Mitgliederliste. Wer nur ein Feld mit Bearbeiten betreut, erreicht dabei nur die Felder, die die eigene Gruppe betreut, und nur die Mitglieder, denen sie gestellt werden.

### Verbesserungen

- **Tabellen in jedem Import.** Mitglieder-, Team-, Quizkatalog- und Kontoauszug-Import sowie das Anlegen von Terminen aus einer Datei lesen neben CSV auch Excel- (xlsx, xls) und OpenDocument-Dateien (ods). Enthält eine Datei mehrere Blätter, wird das Blatt ausgewählt.
- **Mitgliederimport aktualisiert bestehende Mitglieder.** Mitglieder- und Teamimport ordnen jede Zeile den Mitgliedern der Organisation zu und zeigen jede Zeile als neu, vorhanden, möglicherweise dieselbe Person oder ehemaliges Mitglied an. Jede Zeile wird angelegt, aktualisiert oder übersprungen, und der Import wartet, bis jede zweifelhafte Zeile entschieden ist. Eine Zeile mit dem Namen eines vorhandenen Mitglieds, aber anderer E-Mail-Adresse wird nie von selbst angelegt, da Konten nicht zusammengeführt werden können. Passt niemand aus der Organisation, kann eine Person mit demselben vollständigen Namen, bekannt aus einer gemeinsamen Organisation oder einem gemeinsamen Verband, gebeten werden, ihr Konto zu verknüpfen, statt ein zweites anzulegen.
- **Eine Rechnung für mehrere Beschaffungen.** Auf der Seite der Beschaffungen lassen sich mehrere Beschaffungen auswählen und auf einmal einer Rechnung zuordnen, aus den Finanzen gewählt oder in den Rechnungseingang hochgeladen. Ihr Betrag wird gleichmäßig als Preis verteilt, ein von Hand gesetzter Preis bleibt erhalten.
- **Beschaffungen auf Vorrat.** Eine Beschaffung kann ohne Mitglied angelegt werden, um Ausrüstung im Voraus zu kaufen, und mehrere Größen mit Anzahl und Stückpreis werden auf einmal erfasst, etwa zwei in XL und eine in L. Jedes Stück wird eine eigene Beschaffung und kommt ins Lager der Organisation, sobald sie erledigt ist.
- **Mitgliederlisten filtern nach einer Regel.** Die Mitgliederliste und die Mitgliederliste im Inventar lassen sich mit den Blöcken und Bedingungen eingrenzen, die Gruppen und Tags füllen, etwa nach Alter, Dauer der Mitgliedschaft oder der Antwort in einem Feld, anstelle der bisherigen Auswahl aus Mitgliedstypen, Gruppen und Tags, und ein gespeicherter Filter behält seine Regel. Die Mitgliederliste des Verbands bietet denselben Filter mit dem Mitgliedstyp und den eigenen Feldern des Verbands an. Jeder Tab der Mitgliederliste zeigt, wie viele Personen er enthält und, solange ein Filter steht, wie viele davon passen.
- **Wem ein Feld gestellt wird, in der Mitgliederliste.** Die Liste schraffiert die Zellen von Feldern, die einer Person nicht gestellt werden, ein Strich steht für eine noch fehlende Antwort. Spaltenauswahl und Export zeigen hinter jedem Feld, welchen Mitgliedsarten und Gruppen es gestellt wird. Auch Felder, die nur einer Gruppe gestellt werden, haben jetzt eine Spalte.
- **Mitglieder bearbeiten als betreuende Gruppe.** Die Bearbeitungsseite eines Mitglieds zeigt jetzt auch die übrigen Felder, die die Gruppe lesen darf, gesperrt und als nur lesbar gekennzeichnet. In der Mitgliederliste steht der Knopf zum Bearbeiten in der Zeile jedes Mitglieds, bei dem die Gruppe ein Feld bearbeiten darf.
- **Export der Mitgliederliste.** Der CSV- und PDF-Export schreibt Vorname und Nachname in je eine Spalte und enthält genau die gewählten Spalten. Gruppen, die ein Feld betreuen, können es mit den Namen der Mitglieder exportieren, ohne Mitglieder exportieren zu dürfen. Felder, die sie bearbeiten dürfen, lassen sich in der Datei ändern und wieder importieren.
- **Terminliste für eine Gruppe.** Die exportierte Terminliste lässt sich auf Gruppen, Tags und Mitgliedstypen eingrenzen, etwa für einen eigenen Plan je Gruppe. Sie enthält dann die Termine, deren Anmeldung einen dieser Einträge nennt, ein Termin für zwei Gruppen steht also in beiden Listen. Ein Schalter nimmt die Termine für alle mit auf.
- **Ferien und Pausen bei den Terminen.** Der Kalender der Termine zeigt Schulferien und andere Pausen als Balken mit ihrem Namen, ihre Tage sind gestreift. Einmalige Termine während einer Pause stehen jetzt auch dort, wie schon in der Liste. Beim Anlegen mehrerer Termine auf einmal stehen die Pausen in der Tabelle zwischen den Terminen, und Termine innerhalb einer Pause sind markiert. Der Ferienimport trägt neben den Schulferien auch die gesetzlichen Feiertage des Bundeslands ein, etwa den Pfingstmontag, und überspringt, was schon eingetragen ist.
- **Inhalte beim Anlegen mehrerer Termine tauschen.** Beim Anlegen mehrerer Termine auf einmal tauschen zwei Termine ihren Namen und ihre Felder, über die Pfeile neben dem Datum oder durch Ziehen des einen auf den anderen. Datum und Uhrzeit bleiben stehen. Das Feld für den Terminnamen nutzt die ganze Breite seiner Spalte.
- **Anwesenheit prüfen auf dem Handy.** Der Start der Anwesenheitsprüfung scrollt zu den Knöpfen für anwesend, abwesend und abgesagt.
- **Private Tags in den Regeln privater Tags.** Die Regel eines privaten Tags kann andere private Tags prüfen. Ein Tag, dessen Regel private Tags prüft, bleibt privat, bis sie aus der Regel entfernt sind.

### Fehlerbehebungen

- **Zellen in Anführungszeichen wurden beim Import geteilt.** Beim Mitgliederimport teilte eine Zelle in Anführungszeichen mit Zeilenumbruch ihre Zeile in zwei, und beim Anlegen von Terminen aus einer Datei wurde eine Zelle in Anführungszeichen mit dem Trennzeichen geteilt. In beiden Fällen landeten Werte in falschen Spalten. Solche Zellen werden jetzt als eine gelesen.
- **Kaputte Umlaute in exportierten Tabellen.** Excel zeigte Umlaute und andere Sonderzeichen in einem CSV-Export der Mitgliederliste, von Anmeldungen, von Anmeldungen und Anwesenheiten einer Terminreihe und von im Browser exportierten Listen als fremde Zeichen. Jeder CSV-Export ist jetzt als UTF-8 gekennzeichnet.
- **Felder fehlten in der Mitgliederliste und ihrem Export.** Felder, die nur Erziehungsberechtigten oder Probemitgliedern gestellt werden, blieben in der Mitgliederliste leer, und im Export fehlte ihre Spalte samt Kopfzeile, auch für die Leitung. Auch Antworten auf Felder, die gewöhnlichen Mitgliedern nicht gestellt werden, zeigte die Liste nicht an. Wer Mitglieder einsehen darf, liest jetzt in Liste, Export und Regeln jedes Profilfeld, auch solche nur für Team oder Leitung, wie auf der Seite des Mitglieds.
- **Seiten ohne Berechtigung über die Adresse erreichbar.** Seiten, die im Menü mangels Berechtigung fehlen, etwa die Einstellungen der Profilfelder, ließen sich über ihre Adresse trotzdem öffnen, auch wenn der Server Laden oder Speichern ablehnte. Ihre Adresse führt jetzt zur Übersicht.
- **Ausgetretene Mitglieder in Anwesenheiten als Nummer.** Im Anwesenheitsbericht standen ausgetretene Mitglieder als Nummer statt mit ihrem Namen, und der gedruckte Anwesenheitsbogen ließ sie weg. Beide zeigen sie jetzt unter dem Namen, unter dem sie beim Austritt bekannt waren.
- **Mitglieder beim Anlegen mehrerer Termine.** Beim Anlegen mehrerer Termine auf einmal stand in Feldern für Mitglieder niemand zur Auswahl. Jetzt lassen sich dort die Mitglieder wählen, die das Feld zulässt, für einen einzelnen Termin und für alle auf einmal.
- **Farben fehlten nach dem Import von Dokumenten.** Farbiger und markierter Text aus einer Word- (docx) oder OpenDocument-Datei (odt) kam im Wiki und in Dokumentvorlagen ohne seine Farben an. Textfarben und Markierungen bleiben jetzt erhalten. Schwarzer und weißer Text ohne Markierung wird zu normalem Text, damit er im hellen und im dunklen Design lesbar bleibt. Die Farben, die Word jeder Überschrift gibt, fallen weg, eine von Hand gefärbte Überschrift behält ihre Farbe.
- **Terminsuche ließ Felder aus.** Die Suche in den Terminen fand nur Titel und Beschreibungen, obwohl das Suchfeld auch Feldinhalte ankündigt. Jetzt werden auch die Inhalte der Felder durchsucht, Mitglieder über ihren Namen. Ein Inhalt, der nur für ein Datum eines wiederkehrenden Termins gilt, führt zu diesem Datum.
- **Wochentag und Spalten der exportierten Terminliste.** Die Spalte mit dem Wochentag blieb bei einmaligen und jährlichen Terminen leer, und alle Spalten waren unabhängig vom Inhalt gleich breit. Der Wochentag steht jetzt bei jedem aufgeführten Datum, und jede Spalte ist so breit wie ihr Inhalt.

## v26.29.0

Organisationen führen ihre Finanzen in Ember: Konten, Buchungen, Rechnungen und Budgets an einem Ort. Mitglieder beantragen Erstattungen und zahlen ihre Beiträge mit einem Zahlungscode für die Banking-App. Organisationen schließen sich zu Föderationsgruppen zusammen und teilen mit der ganzen Gruppe statt mit jedem Partner einzeln. Ein Fragenkatalog lässt sich live auf dem Beamer spielen, und alle antworten auf dem eigenen Handy.

### Neue Funktionen

- **Finanzkonten und Buchungen.** Eine Organisation legt Inhaber und Konten an, mit Kassenwarten und Lesenden je Konto, und kann ein Konto für alle Mitglieder öffnen. Buchungen haben eine Kategorie und einen Zahlungspartner und werden je Konto und Jahr nummeriert; Umbuchungen bewegen Geld zwischen zwei Konten. Jedes Konto zeigt seinen Stand je Geschäftsjahr. Das Geschäftsjahr kann in jedem Monat beginnen, und seine Buchungen tragen dann beide Jahre in der Nummer, etwa 2026/27-0007. Die neue Berechtigung „Finanzen einrichten“ deckt all das ab; Buchungen und Kontostände sieht nur, wer das Konto auch einsieht. Die Finanzseiten zeigen jedem Mitglied nur, was seine Rolle in den Finanzen erreicht.
- **Verlauf der Finanzen.** Jede Änderung an den Finanzen wird mit Person und Zeitpunkt festgehalten. Die Kontoseite listet die Änderungen zusammen mit Jahresabschlüssen und ausgestellten Dokumenten auf, und Buchungen, offene Posten, Rechnungen und Erstattungen haben einen eigenen Verlauf. Eine gelöschte Buchung hinterlässt eine sichtbare Lücke in der Nummerierung mit ihrem alten Inhalt. Der Jahresbericht führt die Buchungen auf, die nach ihrem Buchungstag geändert oder gelöscht wurden.
- **Rechnungen.** Eingangs- und Ausgangsrechnungen liegen bei den Finanzen auf einer Seite mit den Reitern Eingang, Eingehend und Ausgehend, und neue kommen zur Prüfung in den Eingang, auch über eine Post-Import-Regel, die Anhänge ablegt. E-Rechnungen (ZUGFeRD, Factur-X, XRechnung) und der aufgedruckte Zahlungscode füllen Nummer, Daten, Betrag, Umsatzsteuer und Bankverbindung von selbst aus; von Hand Eingetragenes bleibt. Eine E-Rechnung bringt ihre Positionen mit, und eine, die nur als XML kommt, erscheint so, wie sie gedruckt aussähe. Jede Rechnung zeigt, auf welches Budget ihre Zahlung zählt, und beim Bezahlen einer Eingangsrechnung erscheint ein Zahlungscode für die Banking-App. Eine Rechnung lässt sich ganz oder in Teilen bezahlen, und die Liste zeigt den offenen Betrag, ebenso die offenen Posten aus Rechnungen und Beiträgen auf jedem Konto. Ist eine Rechnung ganz bezahlt, bekommt ihre PDF eine Kopie mit Bezahlt-Stempel, und eine Rechnung mit einer Zahlung bleibt zehn Jahre nach dem Ende des Geschäftsjahres ihrer letzten Zahlung erhalten.
- **Budgets und Finanzübersicht.** Budgets werden je Geschäftsjahr als Baum aus Rahmen und Teilen geplant, jedes mit erwarteten Ausgaben, erwarteten Einnahmen und dem Saldo aus beiden. Verantwortliche teilen ihre Budgets weiter auf, und ein Umschalter markiert, wo das Gebuchte vom Plan abweicht. Die Übersicht der Finanzen beginnt mit den eigenen Beiträgen, Erstattungen, der Bankverbindung und den Spenden eines Mitglieds. Darunter folgen lesbare Konten, wartende Rechnungen, Summen je Kategorie, laufende Budgets, offene Erstattungen und fehlende Beiträge. Wer ein Konto liest oder ein Budget verantwortet, sieht die zugehörigen Budgets, das Gebuchte eines Budgets aber nur, wenn er jedes Konto liest, auf dem dafür gebucht wurde. Eine Organisation kann den Plan für Mitglieder mit dem Recht „Haushaltsplan einsehen“ öffnen oder ihn mit einem Seitenbaustein öffentlich zeigen.
- **Budgets von Terminen und Beschaffungen.** Ein Termin oder eine Terminreihe kann ein Budget des Geschäftsjahrs nutzen, in dem er stattfindet; gewählt wird es von denen, die Termine bearbeiten. Seine Seite zeigt das Budget mit Plan und Stand, soweit der Haushaltsplan sie dem Leser zeigt. Termine einer Terminreihe ohne eigenes Budget nutzen das der Reihe. Teilnahmebeiträge des Termins beginnen auf Konto, Topf und Kategorie des Budgets. Eine Erstattung kann den Termin nennen, für den das Geld ausgegeben wurde, und wer sie sortiert, sieht, wo das Budget des Termins liegt. Wer ein Budget verantwortet, kann eine Beschaffung gegen dieses Budget bestellen, und der Haushaltsplan zeigt neben dem Ausgegebenen, was bestellt und noch nicht bezahlt ist.
- **Adressbuch und Zahlungscodes.** Ein Adressbuch hält Namen und Bankverbindungen von Außenstehenden, und Mitglieder können ihre eigene Bankverbindung hinterlegen. Für jeden Zahlungsempfänger entsteht ein Zahlungscode (GiroCode) für Banking-Apps, mit Betrag und Verwendungszweck. Adressbuch und Bankverbindungen der Mitglieder ändern nur die Kassenwarte eines ganzen Kontos, und das Mitglied und die anderen Kassenwarte erfahren von einer solchen Änderung. Wer nur die Bücher eines Topfs führt, sieht die Bankverbindungen der Zahlungsempfänger dieses Topfs, und jeder Blick darauf wird festgehalten. Jeder Eintrag und jedes Mitglied hat eine Finanzseite mit offenen und bezahlten Posten, Erstattungen, ausgestellten Belegen und den letzten Buchungen, soweit die eigene Rolle reicht. Kassenwarte und wer Erstattungen sortiert, öffnen sie über die Namen in den Finanzlisten und über den Tab Finanzen auf der Seite des Mitglieds.
- **Erstattungen.** Ein Mitglied beantragt in der Übersicht der Finanzen eine Erstattung mit Beleg und verfolgt sie von beantragt über zugeordnet und freigegeben bis bezahlt. Wer die Finanzen einrichtet oder ein ganzes Konto führt, ordnet sie einem Konto und Topf zu oder einem Konto, das eine Partnerorganisation teilt, und einem Topf davon; dorthin geht sie mit Name und Bankverbindung des Mitglieds. Danach liegt sie bei den Kassenwarten des Topfs, sonst des ganzen Kontos, die sie freigeben und auszahlen oder zurück zum Sortieren schicken. Freigabe und Auszahlung übernimmt eine zweite Person; die eigene Erstattung gibt niemand selbst frei. Den Beleg sehen nur das Mitglied und wer die Erstattung sortiert oder bearbeitet. Beantragen braucht das Recht „Erstattungen beantragen“.
- **Mitgliedsbeiträge.** Ein Mitgliedsbeitrag wird einmal angelegt und eröffnet jedes Jahr am Tag der Anforderung das neue Jahr, mit einer Zahlungsaufforderung über Betrag, Empfänger, IBAN und Verwendungszweck und einem Link zum Zahlungscode. Wer im Lauf des Jahres dazukommt, schuldet den Beitrag; wer vor dem Fälligkeitstag geht, bekommt ihn erlassen, solange nichts bezahlt ist. Nach dem Fälligkeitstag geht eine einzige Erinnerung an alle, die noch etwas schulden, und Mitglieder werden benachrichtigt, sobald ihr Beitrag vollständig bezahlt ist. Je Gruppe oder Tag gilt ein abweichender Betrag, bei mehreren der niedrigste, und für Beiträge, die nur einmal verlangt werden, gibt es Sammlungen. Teilzahlungen werden zusammengezählt, Beiträge lassen sich erlassen oder von Hand festsetzen, und wo es erlaubt ist, legen Mitglieder ihren Beitrag selbst höher fest, nie unter dem Mindestbetrag, der als fehlend zählt. Mitglieder sehen ihre Beiträge mit Zahlungscode, Erziehungsberechtigte auch die der betreuten Mitglieder, und zahlen und erhöhen sie ebenso.
- **Töpfe auf einem gemeinsamen Konto.** Ein Konto lässt sich in Töpfe aufteilen, jeder mit eigenem Inhaber, Stand und Anteil am Anfangsbestand, damit zwei Vereine auf einem Bankkonto ihr Geld auseinanderhalten. Jede Buchung, jedes Budget, jeder Mitgliedsbeitrag, jede Sammlung, jede Rechnung und jede Zeile eines Kontoauszugs gehört zu einem Topf, und mehrere Buchungen lassen sich auf einmal in einen anderen Topf verschieben. Für einen Topf lassen sich Personen eintragen, die nur ihn sehen oder führen, ohne den Rest des Kontos zu sehen, und Umbuchungen verschieben Geld zwischen allen Töpfen und Konten, deren Bücher eine Person führt. Ein einzelner Topf lässt sich auch mit einer Partnerorganisation teilen, die dann nur diesen Topf sieht und bebucht, ohne Adressbuch und Bankverbindungen der Mitglieder, und für seine Rechnungen den Zahlungscode abruft. Spendenbescheinigungen und Rechnungen stellt der Inhaber des Topfs aus. Der Jahresbericht lässt sich je Topf erstellen.
- **Teilnahmebeiträge für Termine.** Wer einen Termin bearbeiten darf und die Bücher eines Kontos führt, verlangt beim Erstellen oder Bearbeiten einen Teilnahmebeitrag, auch im Assistenten. Alle, die für das Datum zugesagt sind, schulden ihn. Den Beitrag einer Terminreihe zahlen alle einmal, deren Anmeldung zur Reihe zugesagt ist, egal welche Termine sie gewählt haben. Einzelne Termine einer Reihe können einen eigenen Beitrag verlangen, etwa Verpflegung pro Tag. Ein wiederkehrender Termin verlangt ihn auf der Seite des jeweiligen Datums. Ein Beitrag kann erst ab einem späteren Tag verlangt werden: Bis dahin sehen Mitglieder ihn als noch nicht verlangt, an dem Tag bekommen sie eine Benachrichtigung.
- **Teilnahmebeiträge bezahlen und verfolgen.** Mitglieder sehen ihren Beitrag mit Zahlungscode am Termin, auf der Seite der Terminreihe und in der Übersicht der Finanzen. Wer sich abmeldet, zahlt einen noch offenen Beitrag nicht mehr; wer eine bestätigte Anmeldung ablehnt, wählt, ob der Beitrag geschuldet bleibt. Wer die Anmeldungen bearbeitet, sieht bei jeder Zusage, ob sie bezahlt, teilweise bezahlt, offen oder erlassen ist, ohne Beträge. Mitglieder von Partnerorganisationen werden ihrer Organisation mit einer Sammelrechnung in Rechnung gestellt, in der Rechnungsliste entsprechend markiert. Eine Spalte der Checkliste des Termins kann dem Beitrag folgen und hakt sich selbst ab, sobald jemand vollständig bezahlt hat.
- **Rechnungen ausstellen.** Rechnungen werden im Reiter Ausgehend der Rechnungsseite ausgestellt und entstehen aus der einen Rechnungsvorlage in Gebrauch, die nur ändert, wer die Finanzen einrichtet. Sie werden je Inhaber und Jahr lückenlos nummeriert, etwa RE-2026-0001, und sind in der Liste als ausgestellt markiert. Auf der Seite einer ausgestellten Rechnung lässt sich ihr PDF speichern und per E-Mail verschicken, bis sie storniert ist. Wer nur die Bücher eines Topfs führt, stellt Rechnungen für diesen Topf aus. Eine Rechnung führt Positionen mit Menge, Einheit und Preis auf; ein umsatzsteuerpflichtiger Inhaber weist die Umsatzsteuer je Steuersatz aus, ein nicht umsatzsteuerpflichtiger berechnet keine und druckt stattdessen seinen Hinweis zur Umsatzsteuer. Ein Beitrag lässt sich in Rechnung stellen; seine Zahlung begleicht die Rechnung, die das Mitglied in der Übersicht der Finanzen herunterlädt.
- **Zuwendungsbestätigungen.** Eine Kategorie für Zuwendungsbestätigungen bestätigt ihre Einnahmen als Geldzuwendung oder als Mitgliedsbeitrag. Bestätigungen entstehen aus der einen Vorlage ihrer Art, die in Gebrauch ist, werden nummeriert wie SP-2026-0001 und stehen auf der Seite Bestätigungen, mit Links zu den Buchungen, die sie bestätigen. Eine Spende wird nur einmal bestätigt, danach lässt sich ihre Buchung nicht mehr ändern. In der Übersicht der Finanzen erstellen Mitglieder selbst eine Sammelbestätigung über ihre eigenen Spenden und die der betreuten Kinder, mit der Anschrift aus den Profilfeldern, die die Finanzeinstellungen festlegen. Ist keine Vorlage für Sammelbestätigungen in Gebrauch, wird eine fertige mit dem amtlichen Satz für jede Art von Bescheid angelegt. Bestätigungen tragen den Tag ihrer Ausstellung und werden für eine erst nach heute gebuchte Spende abgelehnt, ebenso sobald der Bescheid älter als fünf Jahre ist, ein Feststellungsbescheid nach § 60a AO älter als drei.
- **Kontoauszüge einlesen.** CAMT.053-Dateien und CSV-Exporte gängiger Banken werden je Konto eingelesen, für andere Aufbauten mit einer Spaltenauswahl. Jede Zeile wird als Zahlung eines offenen Postens des Kontos, einer Rechnung oder eines Beitrags, ganz oder in Teilen, als vorhandene Buchung oder als neue Buchung vorgeschlagen und nach der Durchsicht bestätigt. Eine Zeile mit dem kurzen Kürzel, das vorn im Verwendungszweck eines Beitrags steht, wird schon beim Einlesen als seine Zahlung gebucht, gleich wer gezahlt hat und auch bei Teilzahlungen. Eine Buchung zu einer Zeile behält deren Betrag und Datum, und die Zuordnung jeder bestätigten Zeile lässt sich lösen, worauf die Zeile wieder auf Durchsicht wartet. Fertige Kontoauszüge bleiben beim Konto aufgelistet, und jede gebuchte oder zugeordnete Zeile führt zu ihrer Buchung. Schon eingelesene Zeilen bleiben bei späteren Dateien außen vor.
- **Jahresabschluss und Prüfung.** Kassenwarte schließen ein Geschäftsjahr je Konto ab, nachdem sie den Bestand gezählt haben; ein abgeschlossenes Jahr nimmt keine Änderungen mehr an, und wer die Finanzen einrichtet, kann es mit Begründung wieder öffnen. Der Jahresbericht kommt als PDF und als Archiv mit Buchungsliste und Rechnungsdateien für die Kassenprüfung. Wer nur einen Topf einsieht, erhält Bericht und Archiv dieses Topfs. Ein Jahresbericht je Kontoinhaber umfasst alle seine Konten und seine Töpfe auf Konten anderer Inhaber, mit seinen Summen, für alle, die jedes dieser Konten und jeden dieser Töpfe einsehen; Abschnitte eines noch nicht abgeschlossenen Jahres sind als vorläufig markiert.
- **Konten mit Partnerorganisationen teilen.** Ein Konto lässt sich mit einer Partnerorganisation zum Lesen oder zum Führen teilen. Die Partnerorganisation wählt ihre eigenen Leute und arbeitet auf dem Konto wie auf einem eigenen: Buchungen auf dem Topf ihrer Wahl, Rechnungen, Beiträge und Kontoauszüge. Ein Budget lässt sich an eine Partnerorganisation geben, die es dann aufteilt und nur die Teile auf dem sieht, was sie liest. Jede Änderung einer Partnerorganisation steht beim Konto. Eine Organisation kann Beiträge und Teilnahmebeiträge ihrer Mitglieder auf einem geteilten Konto oder Topf kassieren; die Partnerorganisation bucht, was mit der Referenz eingeht, und meldet jede Zahlung und jede zurückgenommene Zahlung zurück. Das Teilen ist aus, bis es für einen Partner eingeschaltet wird, auch innerhalb eines Verbands.
- **Hinweise und Zähler in den Finanzen.** Die Kassenwarte eines Kontos oder Topfs werden drei Tage vor der Fälligkeit einer erhaltenen Rechnung benachrichtigt. Bei einer gestellten Rechnung, die noch offen ist, kommt die Benachrichtigung am Tag nach der Fälligkeit. Wer den Rechnungseingang sortiert, erfährt von neuen Rechnungen dort, mit einer einzigen Benachrichtigung, solange sie ungelesen ist. Das gilt für Uploads, Mails, bei Beschaffungen hochgeladene Rechnungen und Uploads einer Partnerorganisation. Die Seitenleiste zählt die Rechnungen, Erstattungen und eigenen offenen Beträge, die in den Finanzen warten. Die Übersicht zeigt eine Kachel Finanzen mit den eigenen Beiträgen und Erstattungen und dem, was wartet.
- **Föderationsgruppen.** Eine Organisation tritt einer Föderationsgruppe bei, statt sich mit jedem Mitglied einzeln zu föderieren, und ist mit dem Beitritt Partner aller Mitglieder. Gruppen stehen im Verzeichnis oder sind über einen Gruppencode erreichbar, und sie nehmen Organisationen auf Anfrage oder mit einer Einladung auf. Verwaltende Organisationen nehmen Anfragen an oder lehnen sie ab, entfernen Mitglieder, ernennen weitere Verwaltende und können die Gruppe an eine andere verwaltende Organisation übergeben, auch auf einer anderen Instanz. Jede Organisation kann eine Partnerschaft aus der Gruppe pausieren, ihre Funktionen schalten und einzelne Mitglieder von ihren Partnerschaften ausnehmen. Beim Verlassen einer Gruppe enden die Partnerschaften, die nur die Gruppe gestiftet hat, und eine Organisation, die auf eine andere Instanz umzieht, nimmt ihre Gruppen mit.
- **Teilen mit einer Föderationsgruppe.** Termine, Terminvorlagen, Terminreihen, Neuigkeiten, Wiki-Einträge, Leihangebote, Quizkataloge, Prüfprotokolle und Boards lassen sich mit einer Föderationsgruppe teilen, zusätzlich zu einzelnen Partnern. Eine solche Freigabe erreicht die Mitglieder der Gruppe, wie sie gerade sind: Wer später beitritt, sieht sie, und wer austritt, sieht sie nicht mehr. Die Partneransichten kennzeichnen, was über eine Gruppe kam, und lassen sich nach Gruppe filtern. Im Verleih geht eine Regel für einen einzelnen Partner der Regel für seine Gruppe vor, sodass sich ein Stück einem einzelnen Mitglied vorenthalten lässt. Zugriff auf ein Board über mehrere Gruppen addiert sich für jede Person.
- **Live-Quiz für den Übungsabend.** Ein Live-Quiz startet aus einem Fragenkatalog, mit allen Fragen, einer Kategorie oder einer Auswahl, einer Zeit pro Frage und der Wahl, ob Schnelligkeit zählt. Der Beamer zeigt einen Code und einen QR-Code, und die Mitglieder machen ohne Anmeldung auf dem Handy mit, indem sie ihren Namen wählen. Jede Frage erscheint mit einem Countdown auf dem Beamer und wird auf den Handys beantwortet, Auswahl- und Wahr-oder-falsch-Fragen als große farbige Felder. Nach jeder Frage zeigt der Beamer die richtige Antwort, wie oft jede Antwort gewählt wurde, die Erklärung und die besten Fünf, und jedes Handy zeigt die eigenen Punkte und den eigenen Platz. Am Ende steht ein Siegertreppchen mit der ganzen Rangliste, und jede Antwort zählt im Quiz-Training der Mitglieder und in der Statistik der Frage. Leiten lässt es sich mit dem neuen Recht „Live-Quiz leiten“, das mit dem Einrichten von Tests kommt.
- **Abmeldefrist für Anmeldungen.** Termine, Terminreihen und Vorlagen legen fest, bis wann sich Mitglieder selbst abmelden, als festen Zeitpunkt oder als Zeitspanne vor Beginn. Danach melden nur noch die Organisatoren eine bestätigte Anmeldung ab; eine noch offene Anmeldung oder ein Platz auf der Nachrückliste lässt sich immer zurückziehen. Die Seite des Termins zeigt die Frist.
- **Gruppen betreuen einzelne Profilfelder.** Eine Mitgliedergruppe kann einzelne Profilfelder betreuen, etwa die Jugendleitung das Juleica-Datum aller. Ihre Mitglieder sehen ein solches Feld bei allen, denen es gestellt wird, und ändern es, wo es erlaubt ist, ohne vom übrigen Profil etwas zu sehen. Geändert wird es über „Bearbeiten“ auf der Seite des Mitglieds, das nur diese Felder öffnet; die Seite selbst ist nur zum Lesen da. Die Gruppen werden in den Einstellungen des Felds unter Mitglieder → Einstellungen → Mitglieder Konfiguration gewählt, und niemand kann einer Gruppe mehr Zugriff geben, als er selbst hat. Die neue Berechtigung „Mitgliederliste einsehen“ zeigt, wer Mitglied ist, mit Gruppen und öffentlichen Tags, dazu die Felder, die eine eigene Gruppe betreut. „Mitglieder einsehen“ schließt sie ein, es verliert also niemand etwas. Ablaufdatumsfelder können auch die Gruppen erinnern, die sie pflegen.
- **Änderungsvorschläge für schreibgeschützte Profilfelder.** Ein schreibgeschütztes Profilfeld kann Mitgliedern und Erziehungsberechtigten erlauben, eine neue Angabe vorzuschlagen, mit Notiz und einem Dokument, das das Feld verlangen kann. Wer „Mitglieder bearbeiten“ darf oder das Feld in einer Gruppe mit Bearbeiten betreut, nimmt den Vorschlag unter Mitglieder → Änderungen oder beim Bearbeiten des Mitglieds an oder lehnt ihn ab; eine übernommene Angabe gilt sofort, ihr Dokument landet bei den Dokumenten des Mitglieds.
- **Bedingungen und Formeln in Dokumentvorlagen.** Ein Ankreuzfeld eines PDFs oder eines hochgeladenen Formulars kann statt nach seinem Text nach einer Bedingung über die Werte des Mitglieds ankreuzen. So kreuzen drei Felder für weiblich, männlich und divers genau eines an, und ein viertes steht für „keines davon“. Eine Bedingung wird mit den Namen der Felder geschrieben, die Antworten einer Auswahl stehen zur Wahl. „Wenn …“ setzt in jeden Text einer Vorlage, auch in Briefe, einen Text, der nur dort steht, wo eine Bedingung zutrifft, sonst ein anderer oder keiner. Über einen Schalter an den Texten von PDF- und Formularfeldern, Fragen, Titel und Dateiname wird ein Text stattdessen als Formel geschrieben, mit direkt getippten Feldnamen, etwa um Straße, PLZ und Ort mit Kommas zu verbinden. Fehlt jeder Wert, den eine Bedingung prüft, steht sie unter den fehlenden Werten.
- **Auswertung und Ergebnisse von Tests.** Der neue Reiter „Auswertung“ eines Tests fasst alle abgegebenen Versuche zusammen. Zuerst stehen die Kategorien des Katalogs mit der schwächsten oben, dann die am häufigsten falsch beantworteten Fragen, jeweils mit einem Balken aus richtigen, teilweise richtigen und falschen Antworten. Ein Klick auf eine Kategorie zeigt nur ihre Fragen, und eine Frage zeigt aufgeklappt, was gewählt oder geschrieben wurde. Unter „Meine Ergebnisse“ finden Mitglieder jeden bewerteten Test mit jeder Frage, der eigenen Antwort und der richtigen Lösung. Erziehungsberechtigte sehen die Ergebnisse der Personen, um die sie sich kümmern, in einem Reiter je Person. Ein Ergebnis erscheint, sobald die Bewertung des Versuchs abgeschlossen ist, auch wenn andere den Test noch schreiben.

### Verbesserungen

- **Tests für betreute Mitglieder.** Die Testliste zeigt einen Reiter für jedes betreute Mitglied, und ein dort geöffneter Test wird für dieses Mitglied geschrieben und abgegeben. Welche Tests offen sind, richtet sich nach den Rechten des Mitglieds, auch bei Konten, die sich nur um andere kümmern.
- **Offene Zahlungen unter Aufgaben.** Die Aufgabenseite zeigt jeden offenen, schon verlangten Beitrag des Mitglieds und der Personen, um die es sich kümmert, mit Betrag, Fälligkeit und Zahlcode. Empfänger, IBAN und Verwendungszweck stehen hier und unter Meine Finanzen in eigenen Zeilen zum Kopieren. Mit „Erledigt“ verschwindet eine Zahlung von der Seite, und der Kassenwart sieht die Meldung, bis er den Eingang verbucht.
- **Finanzen in der Schnellsuche und den Statistiken.** Die Schnellsuche findet Rechnungen nach ihrer Nummer, Rechnungen und Beiträge nach ihrer Zahlungsreferenz, Buchungen nach ihrer Nummer wie 2026-0007 und Zuwendungsbestätigungen nach ihrer Nummer. Sie findet nur, was auf Konten und Töpfen liegt, die die suchende Person einsieht. Die Statistiken der Instanz zählen geteilte Konten und Töpfe bei den geteilten Inhalten mit.
- **Ausscheiden mit offenen Finanzen.** Bevor ein Mitglied als ehemalig markiert wird, zeigt der Dialog, was in den Finanzen noch offen ist: offene Posten, laufende Erstattungen und Konten oder Töpfe, für die es als einziger Kassenwart eingetragen ist. Das hält das Ausscheiden nicht auf, und Beträge sieht nur, wer die betroffenen Finanzen einsieht. Danach werden die zuständigen Kassenwarte benachrichtigt, und wo sonst niemand die Bücher führt, alle, die die Finanzen einrichten. Laufende Erstattungen können weiter ausgezahlt werden; Freigabe, Auszahlung und Ablehnung erhält das ehemalige Mitglied per E-Mail, bis die Erstattung abgeschlossen ist. Seine Bankverbindung wird gelöscht, sobald nichts mehr offen ist.
- **Preise, Rechnungen und Erstattungen für Beschaffungen.** Eine Beschaffung kann einen Preis tragen. Führt die Organisation ihre Finanzen in Ember, lässt sich eine offene oder bezahlte eingehende Rechnung mit ihr verknüpfen oder direkt in den Rechnungseingang hochladen. Hat ein Mitglied die Ausrüstung selbst gekauft, wird stattdessen seine bezahlte Erstattung verknüpft. Eine Rechnung oder Erstattung kann mehrere Beschaffungen abdecken, ihr Betrag wird dann gleichmäßig als Preis aufgeteilt und ein von Hand gesetzter Preis bleibt erhalten. Wer Rechnung oder Erstattung in den Finanzen nicht einsehen kann, sieht nur, ob sie beantragt, offen, bezahlt oder storniert ist, nie den Beleg. Die Seite der Beschaffungen zeigt die Kosten je Inventar für Bestelltes und für im laufenden Geschäftsjahr Geliefertes, und die Seite einer Rechnung zeigt ihre Beschaffungen.
- **Quizkataloge und Prüfprotokolle für ausgewählte Partner.** Ein Quizkatalog oder ein Prüfprotokoll wird mit allen Partnern, mit ausgewählten Partnern oder mit Föderationsgruppen geteilt, statt nur ein- oder ausgeschaltet zu werden.
- **Wartelisten vergeben beim Beitritt ein Tag.** Neben der Beitrittsgruppe kann eine Warteliste ein Tag festlegen, das alle Aufgenommenen erhalten. Ein Tag, das seine Mitglieder aus einer Regel nimmt, steht nicht zur Wahl.
- **Bewertungsformeln von Wartelisten.** Formeln verbinden Bedingungen mit und, oder und nicht. Beim Schreiben bietet die Eingabe die Felder, die Funktionen und die Antworten eines Auswahlfelds an und markiert einen Fehler an der Stelle, an der er beginnt. Texte werden ohne Rücksicht auf Groß- und Kleinschreibung verglichen, eine Zahl mit Komma wird als Zahl und ein Datum wie 1.6.2014 als Datum gelesen. Auf Listen, die solche Werte nutzen, können sich dadurch Plätze verschieben. Steht in einer gespeicherten Formel ein Feld in Anführungszeichen, verliert es sie mit dem Update und funktioniert weiter.
- **Platzhalter und Abfragen in Dokumentvorlagen.** Platzhalter erscheinen in allen Texten einer Vorlage mit ihrem Namen, auch in Titel, Dateiname, PDF-Feldern und Formularfeldern. Zwei Funktionen fassen Platzhalter zusammen: Die eine setzt den ersten vorhandenen Wert ein, die andere verbindet alle vorhandenen Werte mit einem Trennzeichen. Mitglied, beide Erziehungsberechtigte, die ausstellende Person und wer ein Dokument erstellt, haben dieselben Platzhalter: Namen, Geburtsdatum, Alter, Mitglied seit, Mitgliedsart, E-Mail-Adresse, Geschlecht, Pronomen und eine Anrede wie „Herr“ oder „Frau“. Ein leerer Wert nimmt das Leerzeichen danach mit, so entsteht ohne Anrede keine Lücke vor dem Namen. Abfragen, die kein Text mehr nutzt, lassen sich in einem Schritt entfernen. Gleichnamige Platzhalter zeigen, woher sie stammen, und jeder volle Name heißt „Vor- und Nachname“.
- **Nachschreiber und Tests ohne Praxisteil.** Wer einzeln für einen Test freigegeben ist, kann ihn bis zum Ende dieser Freigabe schreiben, auch nach dem Ende des Tests, solange er nicht geschlossen ist. Eine Aktion gibt alle frei, für die der Test gedacht ist und die ihn noch nicht geschrieben haben, oder verlängert ihre Frist. Nach dem Ende zeigt der Testlink nur noch diese Nachschreiber. Wer Tests verwaltet, kann einzelnen Mitgliedern den Praxisteil erlassen, beim Freischalten oder später im Menü des Versuchs, und dort auch wieder verlangen. Ein solcher Versuch zählt nur die Theorie gegen die Bestehensgrenze des Tests, und die Versuchsliste markiert ihn mit „ohne Praxisteil“.


### Änderungen

- **Aus der Wache wird die Organisation.** In Oberfläche, Hilfe-Center, Mails und Benachrichtigungen steht Organisation statt Wache, weil Ember auch von Fördervereinen und anderen Vereinigungen genutzt wird. Die Seiten liegen jetzt unter `/org` statt `/station`, die öffentlichen Seiten unter `/public/org` und das Hilfe-Center unter `/helpcenter/org`. Alte Adressen aus Kalendern, Mails, Lesezeichen und gedruckten Bögen funktionieren weiter und führen auf die neuen. Im Inventar stehen Vorgänge, Verloren, Beschädigt und Beschaffung jetzt unter Abwicklung.
- **Finanzen starten ausgeschaltet.** Bei jeder Organisation sind die Finanzen zunächst ausgeschaltet und werden unter den Modulen eingeschaltet, wenn sie gebraucht werden. Beim ersten Einschalten darf der Mitgliedstyp Team Erstattungen beantragen. Die Organisation kann dieses Recht wieder entziehen, und Aus- und Einschalten bringt es nicht zurück. Eine Checkliste in der Einrichtung der Finanzen zeigt, was noch fehlt: ein Kontoinhaber mit Anschrift und Freistellungsbescheid, ein Konto, ein Kassenwart bei jedem Konto und jemand, der Erstattungen beantragen darf. Bis alles erledigt ist, steht dieselbe Checkliste auch in der Übersicht der Finanzen und auf der Startseite. Solange die Finanzen eingeschaltet sind, führt die Modulseite zu ihrer Einrichtung.
- **Zeilenaktionen im Menü.** Zeilen mit mehr als drei Symbolknöpfen behalten ihre Hauptaktion als Knopf, alles Weitere steht in einem Menü mit beschrifteten Einträgen. Das betrifft die öffentlichen Seiten, die Abschnitte von Prüfungsprotokollen, die Warteliste, die bekannten Instanzen, das Fehlerprotokoll und die Kalender-Feeds.
- **Testversuche wieder öffnen nur mit „Tests verwalten“.** Einen abgegebenen Testversuch öffnet nur noch wieder, wer das Recht „Tests verwalten“ hat. Wer Tests nur bewertet, kann das nicht mehr. Ein bewerteter Versuch zeigt die Lösungen, nach dem Wiederöffnen ließen sie sich nutzen.

## v26.28.8

Die Weboberfläche läuft auf einer Node.js-Version mit den neuesten Sicherheitskorrekturen.

### Sicherheit

- **Weboberfläche auf gepatchtem Node.js.** Das Image der Weboberfläche baut auf Node.js 26.15.1 auf. Damit sind die Lücken geschlossen, die das Node.js-Sicherheitsupdate vom Dezember 2026 behebt.

## v26.28.7

Beim Anmelden auf einem neuen Gerät wird die Einwilligung nur einmal abgefragt.

### Fehlerbehebungen

- **Einwilligung beim Anmelden doppelt abgefragt.** Beim Anmelden auf einem neuen Gerät wurde die Einwilligung auf der Anmeldeseite abgefragt und direkt danach noch einmal. Ein Konto, das älteren Texten zugestimmt hatte, wurde außerdem erneut gefragt, obwohl im selben Browser vor dem Anmelden schon den aktuellen zugestimmt worden war. Diese Zustimmung zählt jetzt, und gefragt wird nur einmal.

## v26.28.6

Lange Terminnamen auf dem Dashboard verdrängen ihre Abzeichen nicht mehr.

### Fehlerbehebungen

- **Abgeschnittene Abzeichen unter Meine Anmeldungen.** Auf dem Dashboard schob ein langer Terminname die Kategorie und den Status einer Anmeldung aus der Zeile, sodass sie abgeschnitten waren oder fehlten. Der Name nimmt jetzt bis zu zwei Zeilen ein und wird erst danach gekürzt, beide Abzeichen bleiben sichtbar.

## v26.28.5

Ein abgegebener Testdurchgang lässt sich in den Ergebnissen des Tests wieder öffnen oder löschen. Beim Schreiben eines Tests sind beantwortete Fragen grün markiert.

### Neue Funktionen

- **Eine Frage für später merken.** Beim Schreiben eines Tests legt „Merken und weiter“ eine Frage zur Seite, ihre Nummer wird gelb. Nach der letzten Frage führt der Weiter-Button der Reihe nach durch die gemerkten Fragen, bis sie abgehakt sind.
- **Testdurchgang wieder öffnen oder löschen.** Jeder Durchgang in den Ergebnissen eines Tests hat ein Menü für die Auswertung. Ein wieder geöffneter Durchgang behält seine Antworten, die Person ändert sie und gibt erneut ab. Die Zeit läuft dabei neu, und alle Bewertungen fallen weg. Ein gelöschter Durchgang verliert alle Antworten, und der Test beginnt von vorn.

### Verbesserungen

- **Test per Link auf einem anderen Gerät fortsetzen.** Ein Name, der einen Test per Link schon auf einem Gerät schreibt, lässt sich auf einem anderen Gerät wählen. Nach einer Rückfrage geht der Test dort mit den bisherigen Antworten weiter, und auf dem ersten Gerät ist er beendet.
- **Einen Test schreiben.** Die Nummern der Fragen stehen in einer Zeile, die beim Blättern mitläuft und die aktuelle Frage in der Mitte hält. Beantwortete Fragen sind dort grün markiert. Der Button zum Abgeben erscheint, sobald jede Frage einmal geöffnet wurde. Bis dahin steht dort, wie viele Fragen noch offen sind.

### Fehlerbehebungen

- **Gemischte Fragen in derselben Reihenfolge für alle.** Ein Test mit „Fragen mischen“ mischte die Fragen einmal beim Aktivieren, deshalb sahen alle dieselbe Reihenfolge. Jetzt bekommt jeder Durchgang eine eigene Reihenfolge, in der App, per Link und auf jedem gedruckten Bogen. Die Abschnitte behalten ihre Reihenfolge, gemischt wird nur innerhalb eines Abschnitts.
- **Abgeben eines Tests dauerte lange und konnte scheitern.** Beim Abgeben wurde jede Antwort noch einmal einzeln nacheinander gespeichert, deshalb reagierte die Seite erst nach einer langen Pause. Wer in dieser Zeit erneut drückte, bekam eine Fehlermeldung, obwohl der Test abgegeben war. Jetzt werden nur die seit dem letzten Speichern geänderten Antworten gespeichert, alle auf einmal. Der Button zeigt an, dass der Test abgegeben wird, und lässt sich nicht doppelt drücken.
- **Mehrere Antworten bei Multiple Choice in Tests.** Hatte eine Multiple-Choice-Frage in einem Test nur eine richtige Option, ließ sich anders als im Training nur eine Option ankreuzen. Jetzt wird jede Option einzeln angekreuzt, und die Frage verrät nicht mehr, wie viele Optionen richtig sind.
- **Punkte pro richtiger Antwort für ausgewählte Fragen.** Das Setzen der Punkte pro richtiger Antwort für mehrere ausgewählte Fragen eines Katalogs änderte nur Multiple-Choice-Fragen. Es gilt jetzt für jeden Fragetyp mit Teilpunkten.

## v26.28.4

Der praktische Teil eines Tests wird als Prüfungsprotokoll gewählt, und der Test legt seinen Durchlauf selbst an.

### Verbesserungen

- **Praktischer Teil aus einem Prüfungsprotokoll.** Ein Test mit praktischem Teil wählt jetzt ein Prüfungsprotokoll statt eines vorhandenen Durchlaufs und legt damit einen eigenen Durchlauf an, benannt nach dem Test und datiert auf seinen Beginn. Solange der Durchlauf offen ist, zieht er mit, wenn sich Name oder Beginn des Tests ändern.
- **Testabschnitte ohne Überschrift.** Ein Abschnitt eines Tests kommt ohne Überschrift aus. Er zeigt dann nur seine Nummer statt „Unbenannter Abschnitt“.

### Fehlerbehebungen

- **Wer eine Frage gemeldet hat.** Offene Anmerkungen zu den Fragen eines Katalogs zeigten „Unbekannt“ als Urheber, auch wenn ein Mitglied sie geschrieben hatte. Sie zeigen jetzt den Namen des Mitglieds.

## v26.28.3

Prüfungsläufe wählen ihre Prüflinge nach Rolle, Gruppe und Tag mit einem Und/Oder-Schalter, und ein offener Lauf nimmt weitere Mitglieder auf oder gibt welche ab. Der Betreuerschlüssel der Anwesenheitsabrechnung rechnet für die erste Gruppe Kinder eine feste Zahl an Betreuern ab.

### Verbesserungen

- **Beginn und Ende überall gleich.** Termine, Terminreihen, Anwesenheitslisten, Formulare und Quiz-Tests fragen Beginn und Ende auf dieselbe Weise ab. Ein leeres Ende übernimmt den Beginn, ein geänderter Beginn verschiebt das Ende mit, und ein Ende vor dem Beginn wird angezeigt.
- **Betreuerschlüssel mit erster Gruppe.** Die abgerechnete Anwesenheitsauswertung legt fest, wie viele Betreuer für die erste Gruppe Kinder abrechenbar sind, für jede weitere angefangene Gruppe kommt einer dazu. Standard sind zehn Kinder pro Betreuer und zwei Betreuer für die erste Gruppe: bis zehn Kinder zwei, ab elf drei und ab einundzwanzig vier. Gespeicherte Filter rechnen weiter ab wie bisher. Eine Anwesenheitsliste kann alle anwesenden Betreuer mit ihren vollen Stunden abrechnen, unabhängig von der Zahl der Kinder, etwa bei einer Schulung nur für Betreuer.
- **Prüflinge eines Prüfungslaufs.** Rolle, Gruppe und Tag eines Prüfungslaufs werden mit einem Und/Oder-Schalter verknüpft, wie bei anderen Auswahlen von Personen. Bisher galt immer Oder, ohne dass das zu sehen war. Einzeln gewählte Mitglieder sind immer dabei. Solange ein Lauf offen ist, kommen weitere Mitglieder auf dem gleichen Weg dazu, und ein Mitglied lässt sich aus dem Lauf entfernen. Dabei werden die eingetragenen Ergebnisse gelöscht, und die Rückfrage weist darauf hin.

### Fehlerbehebungen

- **Vorbelegung bei Terminreihen bot verknüpfte Felder an.** Die Feld-Vorbelegung einer Terminreihe listete auch Felder der Anwesenheitsliste, die schon ein Feld der Terminreihe ausfüllt. Diese Felder erscheinen dort nicht mehr, wie schon im Terminformular.
- **Abgeschnittene Zeiten bei Terminen einer Terminreihe.** Beginn und Ende der Termine einer Terminreihe waren so schmal, dass Datum und Uhrzeit abgeschnitten wurden. Sie nehmen jetzt je eine halbe Zeile ein, und ein leeres Ende übernimmt den Beginn, wie im Terminformular.
- **Beitrittsdatum von Mitgliedern aus der Warteliste.** Wer aus einer Warteliste aufgenommen wurde, behielt den Beginn der Probezeit als Beitrittsdatum, sodass die Probezeit als Mitgliedschaft zählte. Die Aufnahme setzt das Beitrittsdatum jetzt auf den Tag der Aufnahme.
- **Große Zahlen beim Umzug einer Organisation.** In manchen Fällen gingen beim Umzug einer Organisation auf einen anderen Server große Zahlen verloren, etwa Dateigrößen über 2 GB. Sie kommen jetzt unverändert an.
- **Hinweise in Dialogen.** Die Erklärung hinter einem Info-Symbol war in Dialogen abgeschnitten und erschien im Browser am Desktop doppelt. Sie öffnet sich jetzt vollständig über dem Symbol, und nur einmal.
- **Neue Termine galten als eingeschränkt.** In manchen Fällen galt ein neu angelegter Termin als nur für einen Teil der Organisation bestimmt und ließ sich deshalb nicht sofort mit Partnern teilen. Ein neuer Termin gilt jetzt für alle, solange keine Zielgruppe festgelegt ist.
- **Katalogauswahl in Testabschnitten.** In manchen Fällen schrumpfte die Katalogauswahl einer Fragen-Quelle auf einen leeren Pfeil. Der gewählte Katalog war dann weder zu sehen noch zu ändern. Die Auswahl behält jetzt ihre Breite, und die Zeile bricht stattdessen um.

## v26.28.2

Fragenkataloge lassen sich für den Quiz-Block der öffentlichen Website freigeben. Die Monitoring-Seiten zeigen korrekte API-Antwortzeiten und benennen jede Art gespeicherter Dateien.

### Fehlerbehebungen

- **API-Status durch offene Nachrichten-Tabs verzerrt.** Auf der Seite API-Status unter Monitoring flossen in die durchschnittlichen Antwortzeiten auch die Verbindungen ein, die einen Nachrichten-Tab aktuell halten und so lange offen bleiben wie der Tab. Diese Verbindung zählt nicht mehr mit, und ihre bisherigen Einträge werden entfernt.
- **Fragenkataloge für die öffentliche Website.** Ein Fragenkatalog ließ sich nicht für den Quiz-Block einer öffentlichen Seite freigeben, weil die Einstellung dafür fehlte. Die Seite des Katalogs hat den Schalter „Auf der öffentlichen Website nutzbar“.
- **Unbenannte Speicherkategorien.** Die Speicherseiten unter Monitoring zeigten manche Kategorien mit ihrem internen Kürzel, etwa die Bilder von Inventaren, Unterschriften und Vorschaubilder von PDF-Vorlagen. Jede Kategorie erscheint mit ihrem Namen.

## v26.28.1

Der Anwesenheitsbericht lässt sich mit einem Betreuerschlüssel abrechnen.

### Verbesserungen

- **Quartalsbericht der Anwesenheit nach Monaten.** Der Ausdruck eines Quartals zeigt auf der ersten Seite das ganze Quartal als Übersicht. Jeder Monat folgt auf einer eigenen Seite mit seiner Übersicht und seinen Terminen.

- **Anwesenheitsbericht mit Betreuerschlüssel.** Der Anwesenheitsbericht lässt sich mit einem Betreuerschlüssel abrechnen: Die gewählten Mitglieder gelten als Betreuer, Kinder, standardmäßig Mitglieder, werden je Termin gezählt. Je angefangene Gruppe von Kindern ist ein Betreuer abrechenbar, standardmäßig acht, einstellbar. Waren mehr Betreuer da, zählen die Stunden jedes Betreuers anteilig. Die Anteile werden je Betreuer zusammengezählt und einmal auf volle Stunden aufgerundet, bei jedem Termin steht der Anteil auf zwei Nachkommastellen gekürzt. Die anwesenden Kinder lassen sich namentlich als Teilnehmer aufführen, und Vorschau, Ausdruck und Tabelle zeigen die abrechenbaren Stunden. Eine gespeicherte Vorlage behält den Betreuerschlüssel.

## v26.28.0

Inventare, ihre Arten und ihre Stücke tragen Dokumente aus der Mediathek, etwa die Anleitung einer Pumpe oder den Prüfbericht einer Leiter. Kopf- und Fußzeilen von Briefen werden einmal angelegt, in benannten Varianten, und jede Briefvorlage, die eine davon druckt, übernimmt eine Änderung ab ihrem nächsten Dokument. Inventare, Anwesenheitsvorlagen, Termine, Terminreihen, Formulare und Umfragen lassen sich mit einem Assistenten Schritt für Schritt anlegen, der zu jeder Antwort zeigt, was sie bewirkt. Das Quiz-Training merkt sich jede Frage und fragt zuerst ab, was fällig ist.

### Neue Funktionen

- **Dokumente an Inventaren, Arten und Stücken.** Dateien aus der Mediathek hängen an einem Inventar, einer Art oder einem einzelnen Stück, jeweils mit Anzeigenamen, Reihenfolge und einem Schalter „Intern“. Die Seite eines Stücks listet erst seine eigenen Dokumente, dann die seiner Art und seines Inventars. Die Arten eines Inventars zeigen, wie viele Dokumente sie haben. Interne Dokumente sehen nur alle, die das Inventar bearbeiten. Ein Mitglied sieht die nicht internen Dokumente eines ihm ausgegebenen Stücks unter Mein Inventar. Dokumente einer Art oder eines Stücks mit „Im Verleih zeigen“ erscheinen für Leihpartner auf der Seite des Leihangebots.
- **Gemeinsame Kopf- und Fußzeilen für Briefe.** Die neue Seite Dokumente → Vorlagen → Kopf- und Fußzeilen hält benannte Varianten von beiden, für eine Wache und für einen Verband. Eine Briefvorlage druckt eine dieser Varianten statt einer eigenen Kopf- oder Fußzeile, ausgewählt in einem Dialog, der jede Variante so zeigt, wie sie gedruckt wird, und die Vorlagen der Wachen eines Verbands dürfen auch seine drucken. Eine geänderte Variante erscheint ab dem nächsten Dokument in jeder Vorlage, die sie druckt; eine Rückfrage vor dem Speichern zeigt, wie viele Vorlagen das sind. Je Teil kann eine Variante der Standard für neue Vorlagen sein.
- **Terminkategorien haben Verwalter.** Für jede Terminkategorie lassen sich Verwalter festlegen: Gruppen, Benutzertypen, Tags oder einzelne Mitglieder. Sie legen die Termine und Terminreihen dieser Kategorie an, ändern, sagen ab und löschen sie und kümmern sich um die Anmeldungen, ohne die wachenweiten Rechte für Termine. Termine verschieben sie nur zwischen Kategorien, die sie verwalten; das Teilen mit Partnerwachen, Vorlagen und die Kategorien selbst bleiben bei den wachenweiten Rechten. Wartende Anmeldungen, abgelaufene Fristen und neue Kommentare zu diesen Terminen erreichen auch die Verwalter der Kategorie, und die Seitenleiste zählt die wartenden Anmeldungen ihrer Kategorien. Die Seite zum Verwalten von Terminen listet nur die Termine und Terminreihen ihrer Kategorien.
- **Schritt für Schritt anlegen.** Inventare, Anwesenheitsvorlagen, Termine, Terminreihen, Formulare und Umfragen lassen sich mit einem Assistenten anlegen, der neben dem gewohnten Knopf zum Anlegen steht. Auf der Terminseite fragt ein einziger Knopf zum Erstellen, was angelegt werden soll und dann, ob per Formular oder mit Assistent. Er fragt eine Sache nach der anderen und zeigt, was aus jeder Antwort folgt. Angelegt wird alles erst am Ende, danach öffnet sich der gewohnte Editor mit dem Hinweis, dass sich dort alles ändern lässt. Eine Terminreihe entsteht zusammen mit ihren Terminen, jeder in seinem Block. Ein angefangener Assistent bleibt zwei Wochen im Browser und wird beim nächsten Öffnen wieder angeboten. Die ersten Schritte einer neuen Wache und der Einrichtungsassistent öffnen den Termin-Assistenten.
- **Quiz-Training mit Gedächtnis.** Das Training bewertet jede Antwort beim Aufdecken und legt jede Frage in eines von fünf Fächern: Eine richtige Antwort rückt sie ein Fach höher, eine falsche zurück ins erste. Eine Frage kommt je nach Fach nach drei, sieben, vierzehn oder dreißig Tagen wieder. Geübt werden zuerst die fälligen Fragen, wahlweise nur die schwachen oder alle, und freie Antworten beurteilt der Lernende selbst mit „Gewusst“ oder „Nicht gewusst“. Jeder Katalog zeigt einen Balken seiner Fächer, und am Ende einer Runde steht, wie die Antworten ausgefallen sind. Das Training lässt sich auf einzelne Kategorien und einen Bereich der Schwierigkeit beschränken. Den Fortschritt sieht nur das Mitglied selbst.
- **Punkte, Serien und Überspringen im Quiz-Training.** Eine richtige Antwort bringt Punkte, mit einem Zuschlag für jede richtige Antwort in Folge, und Ember freut sich mit. Eine Flamme über der Frage zählt die laufende Serie, und drei, fünf und jede zehnte richtige Antwort in Folge werden größer gefeiert. Beim Aufdecken einer Zuordnung ziehen sich die richtigen Linien nacheinander. Am Ende einer Runde zählen die Punkte hoch, daneben steht die längste Serie. Fragen lassen sich ohne Bewertung überspringen, und „Zurück“ zeigt die vorige Frage so, wie sie verlassen wurde. Die Animationen sind kurz und entfallen, wenn das Gerät um weniger Bewegung bittet.
- **Erklärungen zu Quizfragen.** Eine Frage kann erklären, warum ihre Antwort stimmt. Die Erklärung erscheint erst nach dem Beantworten: im Training, im Quiz-Teaser und in der Testauswertung. Die KI entwirft Erklärungen für eine Frage oder eine Auswahl, und gespeichert wird erst, was ein Mensch übernimmt.
- **Statistik je Quizfrage.** Eine geöffnete Frage zeigt, wie oft sie in Tests beantwortet wurde, welcher Anteil ihrer Punkte erreicht wurde, wie oft jede Antwort gewählt wurde und welche falschen Eingaben am häufigsten vorkommen, dazu ihre Ergebnisse im Training. Ab fünf bewerteten Antworten zeigt ein kleiner Balken an jeder Frage den erreichten Anteil, so lässt sich die geschätzte Schwierigkeit mit den echten Ergebnissen vergleichen. Eine falsche Antwort, die niemand wählt, und eine Frage, die fast alle richtig beantworten, sind markiert. Es zählen nur Antworten auf die aktuelle Fassung, eine Änderung an Text, Antworten oder Bild beginnt die Statistik neu.
- **KI-Vorschläge für freie Testantworten, getippte Lücken und Aufzählungen.** In der Testauswertung schlägt die KI für jede offene freie Antwort Punkte und einen Satz Begründung vor, gestartet mit „Mit KI bewerten“ für einen Versuch oder den ganzen Test. Ein Vorschlag zählt erst, wenn ein Mensch ihn in die Punkte übernimmt, und ist dann als übernommen markiert. Eine Antwort, die die KI für richtig hält, die aber nicht in der Musterlösung steht, lässt sich nach einer Korrektur der Schreibweise als Musterlösung ergänzen. Die KI bekommt nur den Text der Antwort, nie den Namen des Mitglieds, und Mitglieder sehen die Vorschläge nicht. Ohne Wortliste getippte Lücken und Aufzählungen, die nicht ganz richtig sind, bekommen ebenfalls einen Vorschlag, Lücke für Lücke und Feld für Feld bewertet, und wer ihn übernimmt, übernimmt auch diese Markierungen.

### Verbesserungen

- **Vorschau beim Bearbeiten von Dateien.** Wo Dateien an einem Termin, einer Vorlage oder einem Inventar hängen, öffnet ein Klick auf eine Datei ihre Vorschau, und jede Datei zeigt ein Vorschaubild.
- **Briefe auf Papier.** Der Vorlageneditor zeigt Kopfzeile, Text und Fußzeile auf einem weißen Blatt mit den Rändern der Seite, im hellen wie im dunklen Modus.
- **Seiteneinstellungen für Briefe.** Der Abstand zwischen Text und Kopf- und Fußzeile lässt sich je Vorlage einstellen, und eine gemeinsame Kopf- oder Fußzeile kann eigene Abstände zum Papierrand und zum Text mitbringen. Die neue Seite „Seite und Schriften“ legt Ränder, Abstände, Schriftgröße und Schriften fest, mit denen neue Briefvorlagen beginnen, für eine Wache und für einen Verband. Bestehende Vorlagen behalten ihre eigenen.
- **Platzhalter in Erklärungen zum Unterschreiben.** Die Erklärung, die eine Person an einer Unterschriftszeile oder einem Unterschriftsfeld im PDF bestätigt, nimmt Platzhalter auf, etwa den Namen des Mitglieds oder den Termin. Sie werden beim Erstellen des Dokuments ausgefüllt, und unterschrieben wird genau dieser Wortlaut.
- **Kopierte Anwesenheitsvorlagen nehmen alles mit.** Eine Kopie übernimmt jetzt auch die Mitgliedstypen und die Regeln für Vor- und Nachbereitung der Vorlage. Eine Regel, deren Gruppe oder Tag es nicht mehr gibt, bleibt dabei weg.
- **Schwierigkeit und Neuschreiben von Quizfragen.** Ein Katalog hat eine Spanne der Schwierigkeit von 1 bis 10, für die die KI Fragen und falsche Antworten schreibt, und ihre falschen Antworten sind schwerer von der richtigen zu unterscheiden. Generierte Fragen verteilen sich gleichmäßig auf diese Spanne und behalten die Stufe, für die sie geschrieben wurden; ein einzelner Eintrag kann die Spanne enger stellen. Jede Frage kann eine eigene Schwierigkeit tragen, von Hand gesetzt oder von der KI eingeschätzt, als kleines Zeichen an der Frage gezeigt, als Filter nutzbar und im Katalog als Verteilung zusammengefasst. Die KI schreibt eine einzelne Frage neu, eine Auswahl oder alle gemeldeten Fragen, auf ihrer eigenen oder einer gewählten Stufe; geänderte Wörter sind markiert, und gespeichert wird erst nach der Durchsicht durch einen Menschen. Wird eine Frage aus einer Meldung heraus neu geschrieben, schließt das Speichern die Meldung. Außerdem prüft die KI Fragen auf Mängel und legt jeden Befund als Meldung an der Frage ab.
- **Die Auflösung markiert die gegebene Antwort.** Wird im Training und im Quiz-Teaser die Lösung aufgedeckt, bleibt die gegebene Antwort stehen, richtige Teile grün und falsche rot; die Testauswertung markiert Antworten genauso. Übersehene richtige Antworten, das richtige Wort einer falschen Lücke und der richtige Platz eines falsch einsortierten Punkts stehen daneben.
- **Tests ziehen Fragen nach Schwierigkeit.** Jede Fragenquelle eines Tests lässt sich auf einen Bereich der Schwierigkeit beschränken, und der Testeditor zeigt, wie viele Fragen passen.
- **Quizfragen verschieben und kopieren.** Ausgewählte Fragen lassen sich in einen anderen Katalog der Organisation verschieben oder kopieren. Verschobene Fragen behalten ihre Tests, Antworten, Meldungen und Statistik. Eine Frage, aus der ein laufender Test zieht, bleibt, wo sie ist, und der Dialog zeigt, welcher Test aus ihr zieht. Kopien nehmen die Bilder mit.
- **Kategorien eines Quizkatalogs.** Ein Katalog listet nur die Kategorien, die seine Fragen haben, jeweils mit der Zahl ihrer Fragen. Beim Bearbeiten einer Frage stehen diese Kategorien mit derselben Zahl oben in der Auswahl, darunter alle weiteren Kategorien der Organisation.
- **KI-Einstellungen öffnen sich bei Bedarf.** Eine KI-Aktion ohne hinterlegten Schlüssel öffnet die KI-Einstellungen in einem Dialog. Sobald dort ein Schlüssel gespeichert ist, läuft die Aktion weiter.
- **Falsche Antworten für einen ganzen Katalog.** Die Seite, die falsche Antworten für alle Multiple-Choice-Fragen eines Katalogs erzeugt, ergänzt auch Ablenker bei Zuordnungsfragen. Neben „Hinzufügen“ und „Auffüllen auf Antworten insgesamt“ kann sie auf eine Zahl falscher Antworten auffüllen. Dieselbe Auswahl gibt es beim Erzeugen falscher Antworten für eine einzelne Frage.
- **Antworten in der Testauswertung markieren.** In der Auswertung eines Tests zeigt jedes Feld einer Aufzählung, ob es als richtig zählt, und ein Klick ändert das, wobei sich die Punkte sofort anpassen, wie schon bei den Lücken eines Lückentexts. Bei Freitext ist der Haken oder das Kreuz umrandet, solange die Antwort als richtig oder falsch zählt. Eine als richtig gezählte Lücke oder ein Feld, das noch nicht in der Lösung steht, lässt sich mit einem Plus übernehmen, als weitere Variante der Lücke oder als erlaubte Antwort der Aufzählung.
- **Mehrere richtige Wörter in einer Lücke.** Eine Lücke eines Lückentexts kann mehrere Wörter gelten lassen, in ihrer Klammer mit einem Strich getrennt, etwa Brände oder Feuer. Das erste Wort steht als Lösung da, und jedes zählt in Tests, im Training und in deren Statistik als richtig. Generierte Lückentexte können solche Varianten mitbringen.
- **Aufbau generierter Fragen.** Die Fragengenerierung bietet jeden Text-Fragetyp an, auch Aufzählungen. Jeder Eintrag legt mit Spannen fest, wie seine Fragen aufgebaut sind, etwa die richtigen und falschen Antworten bei Multiple Choice oder Sätze und Lücken bei Lückentexten. Der Browser merkt sich diese Zahlen je Fragetyp. Ein Eintrag kann mehrere Kategorien haben, die Anzahl gilt dann für jede davon. Fragen, die sich nicht an die Zahlen halten, werden verworfen, und die Prüfung zeigt, wie viele der angefragten Fragen fehlen. Beim Neu-Generieren mit KI bleibt die Größe der Fragen erhalten, und dieselben Zahlen lassen sich einstellen, bei mehreren Fragen je Fragetyp.

### Änderungen

- **Wer Termine bearbeitet, verwaltet auch ihre Anmeldungen.** Wer Termine erstellen und bearbeiten darf, bestätigt und lehnt auch ihre Anmeldungen ab, ohne das eigene Recht für Anmeldungen.
- **Arten klappen in der Liste auf.** Auf der Bearbeitungsseite eines Inventars öffnet ein Klick auf eine Art sie direkt in der Liste, mit Name, Symbol, Foto, Feldern und Dokumenten, statt in einem Fenster. Löschen liegt im Aktionsmenü neben der Art.
- **Aufzählungen mit einem Feld je Antwort.** Eine Aufzählung zeigt für jede erwartete Antwort ein nummeriertes Feld, und jede Aufzählung legt diese Zahl fest. Eine Antwort zählt, wenn ein Feld sie enthält, auch mitten in einem längeren Text, unabhängig von Groß- und Kleinschreibung und mit kleinem Tippfehler. Mehrere Antworten in einem Feld zählen ebenfalls. Wo die Reihenfolge wichtig ist, zählen die Antworten in jeder Reihenfolge, und wer alle in der richtigen Reihenfolge nennt, bekommt einen Punkt dazu, den der Frageneditor ändern kann. Die Testauswertung zeigt diesen Punkt als eigene Markierung.
- **Punkte aus den Teilen einer Frage.** Multiple Choice, Lückentext, Zuordnen, Reihenfolge, Aufzählung und Bildfragen bekommen ihre Punkte immer aus ihren Teilen und den Punkten je richtiger Antwort. Ihre Gesamtpunktzahl lässt sich nicht mehr von Hand setzen. Fragen mit einer von Hand gesetzten Gesamtpunktzahl behalten sie, ihre Punkte je richtiger Antwort werden passend angepasst. Freitext, Bild mit Text und Wahr oder falsch behalten ihre eigenen Punkte.
- **Aufgeräumtes Dokumente-Menü.** Im Menü Dokumente stehen Ablage und erstellte Dokumente zusammen unter Ablage, Vorlagen, Kopf- und Fußzeilen und Schriftarten unter Vorlagen. Der Eintrag Selbst erstellen erscheint nur, wenn eine Vorlage für die eigene Person oder ein betreutes Mitglied freigegeben ist.

### Fehlerbehebungen

- **Fehlende Knöpfe zum Bearbeiten von Terminen.** Wer Termine erstellen durfte, aber keinen vollen Zugriff auf Termine hatte, sah keine Knöpfe zum Bearbeiten, Absagen oder Löschen eines Termins und keinen zum Anlegen. Die Knöpfe richten sich jetzt nach der Berechtigung „Termine erstellen“.
- **Keine Zahl wartender Anmeldungen für Anmeldeverwalter.** Wer Anmeldungen verwaltet, aber keinen vollen Zugriff auf Termine hat, sah in der Seitenleiste keine Zahl wartender Anmeldungen. Die Zahl erscheint jetzt auch für sie.
- **Zuordnungsfragen auf dem Handy verrutscht.** Lange Begriffe einer Zuordnungsfrage liefen über den Bildschirmrand, und die Linie zum zuletzt verbundenen Begriff konnte in dessen Kachel enden. Begriffe brechen jetzt um, und jede Linie endet am Rand ihrer Kachel.
- **Begriffe auf beschrifteten Bildern verdeckten sich.** Lagen Nummern dicht beieinander, verdeckte ein dort abgelegter Begriff die nächste Nummer und deren Begriff. Begriffe stehen jetzt unter ihrer Nummer, nicht breiter als der Platz daneben, und treten zur Seite, solange ein weiterer Begriff abgelegt wird.
- **Ganz richtige Antworten zählten nur halb.** Zuordnungs- und Reihenfolgefragen, die vor Einführung der halben Punkte je richtigem Teil angelegt wurden, brachten auch ganz richtig nur die Hälfte ihrer Punkte. Im Training erschien eine solche Antwort als teilweise richtig. Diese Fragen behalten jetzt ihre Punkte je Teil, und eine Antwort mit allen Teilen richtig bringt immer alle Punkte.
- **Von KI geänderte Fragen blieben als geprüft markiert.** Falsche Antworten, Ablenker beim Zuordnen und Erklärungen, die eine KI in eine Frage schrieb, ließen sie als Frage einer Person oder als geprüfte KI-Frage stehen. Eine solche Frage wird jetzt als ungeprüfte KI-Frage gespeichert und muss erneut geprüft werden. Das gilt auch für importierte Fragen, die falsche Antworten von einer KI erhalten haben.
- **Lösung bei Bildfragen fehlte in der Testauswertung.** In der Auswertung eines Tests zeigte eine „Bild & Text“-Frage die gegebene Antwort, aber nicht die Lösung der Frage. Die Lösung steht jetzt unter der Antwort.
- **Aufzählungen falsch bewertet.** Aufzählungen aus dem Frageneditor brachten in Tests keine Punkte, auch wenn alles richtig war. Die Zeilen, die in einem Test zu einer Aufzählung geschrieben wurden, wurden nicht gespeichert, sodass die Auswertung keine Antwort zeigte. Eine Aufzählung, die drei Antworten erwartet, aber zehn gelten lässt, brachte Punkte für alle zehn, mehr als erreichbar war. Aufzählungen werden jetzt Zeile für Zeile gespeichert und nach den erwarteten Antworten bewertet, weitere erlaubte Antworten gelten als richtige Alternativen. Im Frageneditor lassen sich die Zahl der erwarteten Antworten und die Reihenfolge einstellen.

## v26.27.5

Zu einer Bilder-Zuordnungsfrage lassen sich mehrere Bilder auf einmal hinzufügen.

### Verbesserungen

- **Mehrere Bilder auf einmal beim Bilder-Zuordnen.** Der Editor einer Bilder-Zuordnungsfrage fügt mehrere Bilder in einem Schritt hinzu, je Bild ein Paar. Jedes Paar übernimmt den Begriff aus dem Dateinamen, zum Nachbessern.

### Fehlerbehebungen

- **Schwarze Bilder nach dem Hochladen.** Bilder mit durchsichtigem Hintergrund, etwa Piktogramme, kamen nach dem Hochladen schwarz an, am deutlichsten bei Bilder-Zuordnungsfragen. Durchsichtige Flächen sind jetzt weiß.

## v26.27.4

Lückentexte werden direkt in den Lücken des Textes ausgefüllt.

### Verbesserungen

- **Wörter direkt in den Lücken wählen.** Lückentexte im Training, in Tests und im Quiz-Teaser zeigen ihre Felder direkt in den Lücken des Textes. Eine Lücke öffnet eine schmale Liste der Wörter, bereits eingesetzte Wörter sind dort und in der Wortliste über dem Text durchgestrichen. Ein kleines Kreuz hinter einer gefüllten Lücke leert sie wieder.

### Änderungen

- **Wortauswahl richtet sich nach den falschen Wörtern.** Ein Lückentext bietet seine Wörter genau dann zur Auswahl an, wenn falsche Wörter angegeben sind, auch in Tests und auf dem Papierbogen. Der eigene Dropdown-Schalter im Frageneditor entfällt.

### Fehlerbehebungen

- **Sichtbare Antworten im Lückentext-Training.** Das Training und der Quiz-Teaser auf Seiten zeigten den Text einer Lückentextfrage mit den Antworten in eckigen Klammern. Die Lücken sind jetzt leer, wie in einem Test.

## v26.27.3

Quiztests lassen sich ohne Login per Link und QR-Code auf dem eigenen Handy schreiben. Zuordnungsfragen können Einträge haben, die zu nichts passen.

### Neue Funktionen

- **Quiztests per Link und QR-Code.** Das Menü eines Tests öffnet eine Seite mit seinem Link und einem großen QR-Code, darüber wählen die Personen, für die der Test gedacht ist, ihren Namen und schreiben den Test ohne Login auf dem eigenen Handy. Ein Handy lässt sich für ein anderes freigeben, die bisherigen Antworten bleiben erhalten.
- **Verlassen der Testseite wird gezählt.** Jeder Test, der auf dem Bildschirm geschrieben wird, zählt, wie oft seine Seite durch eine andere App oder einen anderen Tab im Hintergrund war. Die Liste der Versuche und die Auswertung zeigen die Zahl ab einmal.

### Verbesserungen

- **Fragenquellen von Quiztests.** Eine Quelle eines Testabschnitts kann aus mehreren Kategorien ihres Katalogs zugleich ziehen, gleichmäßig verteilt. Die Kategorieauswahl bietet nur Kategorien an, zu denen der gewählte Katalog Fragen enthält. Die Anzahl der Fragen ist auf die Fragen begrenzt, die Katalog und Kategorien enthalten. Eine Quelle, die mehr verlangt, wird beim Speichern abgelehnt.
- **Einträge, die bei Zuordnungen zu nichts passen.** Eine Zuordnungsfrage kann links oder rechts zusätzliche Einträge haben, die zu nichts passen, sodass diese Seite länger ist als die andere. Wer einen davon verbindet, bekommt dafür keinen Punkt. Der Editor zeigt sie unter „Passt zu nichts“ mit einem Schalter für die Seite, und die KI kann sie vorschlagen. Von der KI geschriebene oder umgewandelte Fragen können solche Einträge mitbringen, und die Spalte für falsche Antworten eines Imports fügt sie rechts hinzu. Gedruckte Bögen zeigen sie auf ihrer Seite.

### Änderungen

- **Standardpunkte je richtiger Antwort.** Neue Aufzählungs-, Zuordnungs- und Reihenfolgefragen beginnen mit einem halben Punkt je richtiger Antwort, auch wenn eine KI sie erstellt oder sie importiert werden. Multiple Choice, Lückentext, Freitext, Wahr oder falsch und Bildfragen bleiben bei einem Punkt, importierte Multiple-Choice-Fragen bekommen jetzt einen Punkt statt eines halben. Bestehende Fragen behalten ihre Punkte.

### Fehlerbehebungen

- **Boardzugriff mit „und“ oder „oder“.** Die Zugriffseinstellungen eines Boards zeigten einen Schalter zwischen „und“ und „oder“ ohne Wirkung, denn ein Board lässt alle zu, die zu einem der gewählten Typen, Gruppen oder Tags passen. Der Schalter ist entfernt.
- **Zuordnungen von Papierbögen.** Beim Eintragen eines Papierbogens konnten Zuordnungsfragen trotz richtiger Paare null Punkte bekommen. Die eingetragenen Paare werden jetzt bewertet.
- **Beginn und Ende neuer Quiztests.** Beim Anlegen eines Quiztests eingetragene Start- und Endzeiten wurden nicht gespeichert, der Test zeigte danach keinen Zeitraum. Beide bleiben jetzt von Anfang an erhalten.
- **Testbeschränkungen mit „oder“ verknüpfen.** Beim Anlegen oder Bearbeiten eines Quiztests ließ sich die Zugangsbeschränkung nicht auf „oder“ umstellen, sie blieb mit „und“ verknüpft. Die Auswahl wird jetzt gespeichert und wieder angezeigt.
- **Reihenfolge der Quizfragen.** Nach dem Speichern konnte eine Frage an eine andere Stelle der Fragenliste springen, und Fragen an derselben Stelle wechselten ihre Reihenfolge. Die Liste ist jetzt nach Kategorie und dann nach der Reihenfolge des Anlegens sortiert.

## v26.27.2

Quizfragen, die eine KI geschrieben hat, sind gekennzeichnet, und die Kennzeichnung zeigt, ob jemand sie geprüft hat. Eine KI kann eine Quizfrage in einen anderen Fragetyp umwandeln. Die Fragenliste eines Fragenkatalogs zeigt zu jeder Frage die Antworten, die falschen eingeschlossen. Aufzählungsfragen zeigen im Editor ihren Fragetyp und ihre Punkte.

### Neue Funktionen

- **Quizfragen mit KI umwandeln.** Eine Frage in der Fragenliste lässt sich per KI in einen anderen Fragetyp umwandeln, etwa eine Freitextfrage in eine Multiple-Choice-Frage, und öffnet sich zum Prüfen im Editor, bevor sie gespeichert wird. Mehrere ausgewählte Fragen lassen sich auf einmal umwandeln, Fragen aus einem Test, einem Versuch oder einem gedruckten Bogen behalten dabei ihren Fragetyp.
- **Herkunft von Quizfragen.** Jede Quizfrage hält fest, ob ein Mensch oder eine KI sie geschrieben hat. Fragen, die eine KI generiert, neu geschrieben oder um falsche Antworten ergänzt hat, tragen in der Fragenliste die Kennzeichnung „KI, ungeprüft“. Ein Schalter „Geprüft“ in der Frage markiert sie als geprüft, mehrere ausgewählte Fragen lassen sich auf einmal markieren. Ein Filter über der Liste zeigt die Fragen einer Herkunft. Bestehende Fragen gelten als von Menschen geschrieben.

### Verbesserungen

- **Fragenliste eines Fragenkatalogs.** Jede Frage in der Liste zeigt gleich ihre Antworten, falsche Antwortmöglichkeiten und Wörter gekennzeichnet. Zum Lesen muss sie nicht mehr geöffnet werden. Ein Schalter „Antworten anzeigen“ über der Liste blendet sie wieder aus und bleibt im Browser gespeichert. Eine geöffnete Frage schließt sich mit einem Klick auf ihre Kopfzeile. Beim Schließen mit ungespeicherten Änderungen kommt vorher eine Rückfrage.

### Fehlerbehebungen

- **Aufzählungen im Fragen-Editor.** Beim Bearbeiten einer Aufzählungsfrage blieb das Feld für den Fragetyp leer, und als Punkte stand unabhängig von den Antworten 1 da. Beides stimmt jetzt.

## v26.27.1

Mehrere Gegenstände eines Inventars bekommen in einem Schritt einen Ort, einen Feldwert oder verlieren ihre Kennung. Kennungen sind innerhalb eines Inventars eindeutig, auf Wunsch auch auf der ganzen Instanz. Die Felder einer Art erscheinen am Gegenstand, ausgewählte auch bei Partnerwachen im Verleih. Ein Gegenstand merkt sich seine Kiste und kommt bei der Rückgabe wieder hinein.

### Neue Funktionen

- **Eindeutige Kennungen.** Zwei Gegenstände eines Inventars dürfen nicht dieselbe Kennung tragen, Groß- und Kleinschreibung und Leerzeichen am Rand zählen dabei nicht. Jedes Inventar kann das in seinen Einstellungen abschalten. Administratoren der Instanz können es unter Einstellungen für alle Wachen verlangen, vorher steht dort, wie viele Kennungen schon doppelt vergeben sind. Bestehende Doppelungen bleiben, sind in der Gegenstandsliste als „doppelt“ markiert, und eine abgelehnte Kennung steht direkt am Kennungsfeld.
- **Feldwerte einer Art, am Gegenstand und im Verleih.** Wird beim Bearbeiten oder Anlegen eines Gegenstands eine Art gewählt, erscheinen ihre Felder sofort, und bereits Eingetragenes bleibt bei Feldern gleichen Namens stehen. Die Seite eines Gegenstands zeigt seine Feldwerte, und die Gegenstandsliste kann die Felder jeder Art als Spalten zeigen. Jedes Feld hat den Schalter „Im Verleih zeigen“. Partnerwachen sehen seine Werte dann unter der Art oder dem Einzelstück. Unterscheiden sich die Stücke einer Art darin, stehen sie einzeln da, und eine Partnerwache kann genau eines anfragen.
- **Gegenstände merken sich ihre Kiste.** Ein Gegenstand, der an ein Mitglied geht, merkt sich die Kiste, in der er lag. Beim Zurücknehmen steht „Zurück in <Kiste>“ vorausgewählt, und seine Seite zeigt die Kiste, solange er keinen Ort hat. Ohne Häkchen wird die Kiste vergessen.

### Verbesserungen

- **Viele Gegenstände auf einmal ändern.** Die Auswahlleiste der Gegenstandsliste setzt jetzt den Ort aller ausgewählten Gegenstände, einen Feldwert, den alle haben, und entfernt nach einer Rückfrage ihre Kennungen. Eine Meldung zeigt, wie viele geändert wurden und wie viele unverändert blieben, etwa weil sie verliehen sind. Ein Filter grenzt die Liste auf Gegenstände mit doppelter Kennung ein.
- **Eine Gegenstandsliste auf beiden Inventarseiten.** Die Bearbeitungsseite eines Inventars zeigt dieselbe Gegenstandsliste wie die Detailseite, mit Arten, Orten, Verleihmarken und Auswahlleiste. Der Ort eines Gegenstands in der Liste öffnet seine Kiste im Lager.
- **Das Lager zeigt die Symbole der Gegenstände.** Die Gegenstände einer Kiste erscheinen mit dem Symbol ihrer Art, sonst mit dem ihres Inventars.

### Änderungen

- **Das Lager rückt in der Seitenleiste nach oben.** Der Eintrag Lager steht jetzt direkt unter den Inventaren.

### Sicherheit

- **Kontrollen bleiben in der eigenen Wache.** Bei einer Mitgliederkontrolle ließ sich Ausrüstung für Mitglieder und Gegenstände einer anderen Wache ausgeben oder zurücknehmen, wenn deren Nummer bekannt war. Jeder Schritt einer Mitglieder- oder Behälterkontrolle muss jetzt ein Mitglied, einen Gegenstand oder einen Behälter der kontrollierenden Wache nennen.

## v26.27.0

Personen, die schon ein Konto auf dieser Instanz haben, lassen sich über ihren Namen in eine Wache einladen. Ausrüstung von Partnerwachen findet sich in einem Katalog mit Fotos, Beschreibungen und einem Kalender je Produkt. Eine Anfrageliste sammelt sie und schickt je Wache eine Anfrage. Quiz-Tests lassen sich auf Papier drucken, und die Antworten eines zurückgegebenen Bogens werden danach eingetragen und bewertet.

### Neue Funktionen

- **Personen der Instanz über ihren Namen einladen.** Beim Anlegen eines Mitglieds lassen sich Personen mit einem Konto auf dieser Instanz über ihren Namen finden und um die Verknüpfung ihres Kontos bitten, ohne dass jemand ihre Adresse kennen muss. Gefunden werden Personen, die eine Wache oder einen Verband teilen, alle anderen erst, wenn sie unter Konto → Verknüpfungen „Für alle Wachen auffindbar“ einschalten.
- **Fotos für Inventare und Arten.** Ein Inventar kann ein Foto haben, und eine Art ein eigenes, das ihre Gegenstände stattdessen zeigen. Auch ein einzelnes Stück kann ein eigenes Foto haben. Das Foto erscheint auf der Bestandsseite, auf der Seite eines Gegenstands und in der Übersicht dessen, was die Wache verleiht. Partnerwachen sehen im Ausleih-Katalog das Foto, sonst das Symbol. Mit einer Partnerwache auf einem anderen Server funktioniert das, sobald beide diese Version haben; bis dahin pausiert das Ausleihen zwischen beiden.
- **Kalender-Feeds der Wache.** Eine Wache kann Kalenderabos für gemeinsame Kalender wie einen Bildschirm in der Wache anlegen, jedes mit einer gewählten Sichtbarkeit (öffentlich, alle Mitglieder oder alles) und ohne die Kategorien, die es weglassen soll. Die Terminverwaltung pflegt sie unter Termine → Kalender-Feeds, die Berechtigung lässt sich auch einzeln vergeben.
- **Ausleih-Katalog und Anfrageliste.** Ausrüstung der Partnerwachen erscheint in einem Katalog, eine Kachel je Inventar. Die Suche findet Namen und Beschreibungen von Inventaren, Arten und einzelnen Stücken. Gewählte Tage, Suche und Filter stehen in der Adresse. Eine Produktseite zeigt die Beschreibung, die Arten mit ihrer freien Anzahl, einzelne Stücke wie ein bestimmtes Spiel, die Adresse der Wache und einen Kalender, was an welchem Tag frei ist. Ausrüstung kommt in eine Anfrageliste der Wache, die vor dem Senden erneut prüft, was noch frei ist, und je Partnerwache eine Anfrage schickt. Die Notiz geht als erste Nachricht mit, und eine beantwortete Anfrage lässt sich mit „Erneut ausleihen“ wieder in die Liste legen.
- **Sets für den Verleih.** Ausrüstung eines Inventars, die meist zusammen verliehen wird, lässt sich zu einem Set bündeln, etwa ein Zelt mit vier Bierbänken. Ein Set hat einen eigenen Namen, eine Beschreibung und ein Foto und wird auf der Inventarseite oder auf der Angebotsseite angelegt. Eine Partnerwache sieht ein Set nur, wenn ihr alle seine Teile angeboten werden. Es erscheint als eigene Kachel im Katalog, mit einer eigenen Zeile im Kalender der Produktseite. Partnerwachen leihen es als Ganzes über die Anfrageliste oder auf der Ausrüstungsseite eines Termins aus. Die Anfrage enthält die Teile, und in ihrer ersten Nachricht steht der Name des Sets.
- **Beschreibungen für den Verleih.** Inventare, Arten und einzelne Stücke haben eine Beschreibung in Markdown, die Partnerwachen im Katalog lesen.
- **Angebotsseite für den Verleih.** Unter Verleih → Angebot stehen die Inventare der Wache so, wie Partner sie sehen. Wem ein Inventar, eine Art oder ein Stück angeboten wird, lässt sich direkt ändern, auch für mehrere Zeilen auf einmal. Texte und Fotos werden neben der Liste bearbeitet, und „Ansehen als“ graut aus, was einer Partnerwache nicht angeboten wird.
- **Verleih-Kalender.** Unter Verleih → Kalender ist jedes Produkt eine Zeile über vier Wochen. Anfragen sind Balken, Sperrzeiten schraffiert, und Tage mit mehr Anfragen als Bestand sind markiert. Wer über die Tage eines Produkts, einer seiner Arten oder über die Daten zieht, sperrt sie dafür oder für die ganze Wache. Eine Sperre nimmt alles, eine Anzahl oder bestimmte Gegenstände, etwa drei Spiele für das eigene Zeltlager.
- **Rückgabe prüfen und erinnern.** Zurückgekommene Ausrüstung wird Stück für Stück als in Ordnung, beschädigt oder fehlend eingetragen. Fehlende Stücke gelten als verloren, und das Ergebnis geht als Nachricht an die ausleihende Wache. An überfällige Ausrüstung lässt sich mit einem Klick erinnern, und einen Tag nach dem letzten Tag geht einmal von selbst eine Erinnerung raus.
- **Beschädigte Ausrüstung.** Ein Stück lässt sich auf seiner Seite, bei einer Mitglieder- oder Behälterprüfung oder bei der Rückgabe aus einer Ausleihe als beschädigt melden. Auf seiner Seite, bei der Mitgliederprüfung und bei der Rückgabe kommt eine Notiz dazu. Ein beschädigtes Stück wird nicht ausgegeben, nicht verliehen und nicht als frei gezählt, bis es als repariert gemeldet ist. Hat ein Mitglied ein Stück aus einem Inventar gleicher Stücke, wird ein Tausch in derselben Größe gestartet, sofern die Wache Bewegungen nutzt. Inventar → Organisation → Beschädigt listet alle beschädigten Stücke mit ihrer Notiz, und ein Stück, das sich nicht mehr reparieren lässt, wird wie ein verlorenes aufgegeben.
- **Benachrichtigungen und Ersatz für verlorene und beschädigte Ausrüstung.** Wer sich um das Inventar kümmert, bekommt eine Benachrichtigung, sobald ein Stück als beschädigt oder verloren markiert wird, mit einem Link auf die passende Liste. In den Listen verlorener und beschädigter Ausrüstung öffnet „Nachbeschaffen“ eine Beschaffung für den Ersatz, mit Inventar, Größe, Mitglied und Notiz schon ausgefüllt. Die Zeile zeigt danach, ob der Ersatz geplant oder bestellt ist, und führt zur Beschaffung oder zum Vorgang, der schon Ersatz bringt. Ist der Ersatz da, wird das alte Stück als ersetzt ausgebucht: Es verschwindet aus dem Inventar und allen Zählungen und bleibt in einem Verlustbuch. Die Seite eines Mitglieds zeigt, was es verloren hat und ersetzt bekam.
- **Bildfragen im Quiz.** Zwei neue Fragetypen arbeiten mit Bildern. „Bild beschriften“ setzt Begriffe auf das Bild einer Frage, entweder auf nummerierte Marker oder in Zonen, die nicht zu sehen sind. „Bilder zuordnen“ ordnet jedem von mehreren Bildern seinen Begriff zu. Beide können falsche Begriffe zur Auswahl haben. Begriffe werden angetippt, gezogen oder per Tastatur gesetzt, und beide Typen werden automatisch bewertet. Gedruckte Bögen zeigen nummerierte Marker oder Bilder mit Buchstaben, und Bewertung und Training zeigen zu jedem Begriff, wo er hingehört.
- **Quiz-Tests auf Papier.** Ein laufender Test lässt sich als Papierbögen drucken, als Anzahl leerer Bögen oder als Bogen mit Namen für jede gewählte Person. Jeder Bogen hat einen Code und einen QR-Code und mischt seine Antworten in eigener Reihenfolge. Der Code öffnet eine Seite, auf der die Antworten in der gedruckten Reihenfolge eingetragen werden, und das Ergebnis wird bewertet wie ein Test am Bildschirm. Die Testseite listet alle gedruckten Bögen mit ihrem Stand, und ein Bogen, der nicht zurückkam, lässt sich ungültig machen. Versuche aus Papierbögen tragen die Markierung „Papier“.
- **Praktischer Teil für Quiz-Tests.** Ein Test kann einen Durchlauf eines Prüfungsprotokolls als praktischen Teil festlegen, mit einer optionalen Bestehensgrenze über Theorie und Praxis zusammen. Wer den Test abgibt, ob am Bildschirm oder auf Papier, kommt in diesen Durchlauf. Danach sieht die Person, zu welchen Stationen sie geht und wer dort prüft, und gedruckte Bögen zeigen dasselbe unter dem Titel. Versuchsliste und Bewertungsseite zeigen Theorie, Praxis und Gesamtpunkte mit bestanden oder nicht bestanden. Liegt ein Abschnitt des Protokolls unter seiner eigenen Grenze, ist der Test nicht bestanden, egal wie hoch die Summe ist. Ein Ergebnis, das schon vor dem Test im Durchlauf steht, lässt sich mit einem Klick übernehmen.

### Verbesserungen

- **Arten und Tags auf den Inventarseiten.** Auf der Bestandsseite lassen sich mehrere Gegenstände auswählen und in einem Schritt einer Art zuordnen oder Tags hinzufügen und entfernen. Die Suche eines Inventars findet Gegenstände über ihre Art und ihre Tags, auch wenn diese Spalten ausgeblendet sind. Freie Gegenstände zum Ausgeben zeigen ihre Art. Die Seite eines Gegenstands zeigt seine Tags, und beim Bearbeiten lassen sie sich ändern.
- **Symbole von Inventaren und Arten.** Das Symbol eines Inventars, einer Art oder eines Behältertyps wird durch Auswahl eines anderen ersetzt, ohne das alte erst zu entfernen. Die Liste zeigt alle Symbole statt nur der ersten. Neue Symbole gibt es für Möbel, Anhänger, Grill, Hüpfburg und andere Dinge für Feste und Veranstaltungen. Gegenstände zeigen das Symbol ihrer Art, wenn die Art eines hat.
- **Karten zu Terminorten auf Wunsch, mit Navigation.** Ein Ort mit Markierung auf der Seite eines Termins zeigt hinter seiner Adresse einen Kartenknopf, und die Karte öffnet sich erst auf Knopfdruck. Unter der Karte starten Links die Navigation dorthin. Android-Handys bieten dabei ihre eigene Auswahl an Navigations-Apps an. iPhones und Computer bekommen Apple Karten und Google Maps, der Link zu OpenStreetMap bleibt.
- **Jedes Ortsfeld als Ort im Kalender.** Ein Ortsfeld eines Termins, einer Vorlage oder einer Terminreihe lässt sich als Ort im Kalender markieren. Nur ein Ortsfeld je Formular trägt die Markierung, und die eigene Markierung eines Termins geht der seiner Terminreihe vor.
- **Treffpunkt in Termindokumenten.** Dokumente für Termine haben einen neuen Platzhalter für den Treffpunkt. Der Platzhalter für den Ort zeigt weiter, wo der Termin stattfindet, so bleiben Fotoerlaubnisse und ähnliche Formulare, wie sie sind.
- **Erste Schritte kommen zu dritt.** Die Startseite zeigt höchstens drei erste Schritte gleichzeitig, die Einrichtung der Wache vor den eigenen. Ein Schritt, der auf einem anderen aufbaut, erscheint erst, wenn dieser erledigt oder übersprungen ist, etwa das Einladen von Mitgliedern nach dem Mailversand.
- **Beschaffungen werden geplant, bestellt und zusammengezählt.** Die Beschaffungsseite zeigt zuerst die offenen Beschaffungen. Eine neue Beschaffung ist geplant, bis sie als bestellt markiert wird, und die Seite zeigt, wann und von wem sie bestellt wurde. Über der Liste steht, wie viel je Inventar und Größe noch zu beschaffen ist, und ein Klick auf eine Zeile zeigt nur deren Beschaffungen. Erledigte stehen darunter in einem eingeklappten Bereich, die neuesten zuerst. Ob eine Beschaffung ein Stück der Wache oder des Trägers bringt, legt bei internen und externen Inventaren ihre Art fest, ein gemischtes Inventar hält es je Beschaffung fest. Was einem Mitglied noch fehlt, lässt sich direkt auf seiner Seite beschaffen, und dort wie in der Übersicht der Mitglieder und ihrer Ausrüstung steht dann die offene Beschaffung.
- **Mitglieder- und Behälterprüfung getrennt schaltbar.** Inventarprüfungen haben auf der Modulseite zwei eigene Teile: die Ausrüstung eines Mitglieds prüfen und einen Behälter prüfen. Eine Wache kann einen behalten und den anderen abschalten. Die Selbstprüfung ist jetzt ein Teil der Mitgliederprüfung, weil eine geprüfte Selbstprüfung als Mitgliederprüfung festgehalten wird. Wer Inventarprüfungen oder die Mitgliederprüfung abschaltet, schaltet damit auch die Selbstprüfung ab.
- **Eigenes Kalenderabo nach Kategorien.** Das eigene Kalenderabo kann unter Profil → Einstellungen Kategorien weglassen. Termine, zu denen das Mitglied oder jemand in seiner Obhut angemeldet ist, bleiben darin.
- **Berechtigungsauswahl zeigt, was worin enthalten ist.** Ein aufgeklappter Bereich der Berechtigungsauswahl zeigt seine Berechtigungen als Baum, jede eingerückt unter der Berechtigung, die sie enthält. Ist eine Berechtigung in mehreren enthalten, erscheint sie einmal, mit einer Zeile zu den anderen.
- **Wachen nebeneinander in mehreren Tabs.** Jeder Tab im Browser bleibt bei der Wache und dem Verband, die er zeigt, so lassen sich zwei Wachen nebeneinander öffnen. Die Adresse einer Wachenseite enthält ihre Wache, daher öffnet ein kopierter Link oder ein Link in einem neuen Tab dieselbe Wache.
- **Quiz-Kataloge behalten ihre Bilder.** Ein Katalog wird als ZIP-Datei mit allen Bildern exportiert, und beim Import kommen sie mit. Auch beim Kopieren in eine andere Wache und in der öffentlichen Ansicht eines Katalogs sind die Bilder dabei.
- **Eine Antwortreihenfolge je Quiz-Versuch.** Die Antworten eines Tests werden für jeden Versuch einmal gemischt und behalten diese Reihenfolge auch nach dem Neuladen der Seite. Die Bewertungsseite zeigt sie in der Reihenfolge, die die Person gesehen hat. Ein Versuch aus einem Papierbogen behält die Reihenfolge des gedruckten Bogens.

### Sicherheit

- **Verleih-Anfragen und Zuweisungen werden gegen das Angebot geprüft.** Eine Partnerwache konnte Ausrüstung anfragen, die die verleihende Wache ihr nicht freigegeben oder zurückgehalten hatte. Jede Zeile einer Anfrage muss jetzt Ausrüstung nennen, die der anfragenden Wache angeboten wird. Außerdem ließ sich Ausrüstung einer Zeile außerhalb der bearbeiteten Anfrage zuweisen. Jede Zuweisung muss jetzt zu dieser Anfrage gehören. Eine Anfrage geht nur noch ihre vorgesehenen Schritte: Solange Ausrüstung draußen ist, lässt sich die Ausleihe weder abschließen noch absagen, bevor die Rückgabe geprüft ist.

### Änderungen

- **Verleih neu geordnet.** Der Verleih beginnt mit einer Übersicht, was die Wache verleiht und was sie ausleiht, jeweils nach dem nächsten Schritt sortiert, mit allen Anfragen in einer Tabelle darunter. Anfragen werden dort direkt beantwortet. Katalog, Anfrageliste, Angebot und Kalender haben eigene Einträge. Die Seite für geliehene Ausrüstung und das einzelne Anfrageformular entfallen, ihre alten Adressen führen zur Übersicht und zum Katalog. Nur die verleihende Wache trägt die Rückgabe ein, über „Rückgabe prüfen“. Die anfragende Wache kann ihre Anfrage bis zur Übergabe zurückziehen.
- **„Wiedergefunden“ statt „Ersetzt“ bei verlorenen Stücken.** Die Aktion, die ein verlorenes Stück zurückholt, heißt jetzt „Wiedergefunden“. „Ersetzt“ bucht ein verlorenes Stück aus dem Inventar aus und ins Verlustbuch, in der Liste verlorener Ausrüstung und auf der Seite des Stücks.
- **Inventar in der Seitenleiste aufgeräumt.** Vorgänge, Verloren, Beschädigt und Beschaffung stehen im Inventar gemeinsam unter „Organisation“, und „Inventare“ rückt direkt unter die Übersicht. Verlorene Ausrüstung hat dort eine eigene Seite statt eines Abschnitts in der Inventarübersicht.
- **Ausrüstung für Termine zählt wie im Katalog.** Beim Sammeln von Ausrüstung für einen Termin zählt, was Partnerwachen an den Tagen des Termins frei haben, genauso wie im Katalog. Eine Partnerwache mit älterer Version zeigt dort nichts, bis sie aktualisiert.
- **Jede Ausleih-Anfrage hat einen letzten Tag.** Eine Anfrage gilt immer für eine Spanne von Tagen, und ihr letzter Tag kann nicht mehr vor dem ersten liegen. Eine Anfrage ohne letzten Tag erhält beim Update ihren ersten Tag als letzten.
- **Kalenderabos zeigen den Treffpunkt.** Kalenderabos zeigen den markierten Ort als Ort eines Termins und sonst den ersten ausgefüllten Ort. Bestehende Ortsfelder mit dem Namen Treffpunkt werden beim Update markiert. Der Ort der Veranstaltung bleibt in der Beschreibung des Eintrags. Einladungen von der Nachrückliste zeigen denselben Ort.
- **Anfragen ohne Ember werden zu Beschaffungen.** Führt der Träger sein Material nicht in Ember, legt „Anfrage notieren“ in der Inventarübersicht die Anfrage als Beschaffung eines Stücks des Trägers an. Sie trägt den Hinweis „Beim Träger angefragt“. Anfragen an den Träger gibt es nur noch, wenn er sein Material in Ember führt. Sonst sind die Ketten für Anfragen auf der Seite der Abläufe ausgeblendet.
- **Mitgliederdaten und Mitgliederdokumente sind getrennte Rechte.** „Mitglieder einsehen“ umfasst das Einsehen von Mitgliederdokumenten nicht mehr. „Mitglieder bearbeiten“ umfasst nicht mehr das Verwalten von Mitgliederdokumenten, das Erstellen von Dokumenten und das Anfordern von Unterschriften. Wer ein Mitgliederrecht hatte, bekommt beim Update das passende Dokumentrecht dazu, und beides lässt sich nun getrennt vergeben. „Mitgliederdokumente einsehen“ öffnet die Papiere der Wache nicht mehr, dafür braucht es „Dokumente einsehen“. Wer nur Mitglieder oder Mitgliederdokumente einsehen darf, sieht in der Ablage deshalb nur Dokumente, die einem Mitglied zugeordnet sind.
- **Inventuren und Vorgänge legen keine Gegenstände mehr frei an.** Wer Inventuren durchführen oder Vorgänge verwalten darf, kann damit allein außerhalb dieser Abläufe keine Gegenstände des Trägers mehr anlegen. Was eine Inventur oder ein Vorgang selbst erfasst, wird weiterhin angelegt.
- **Keine Benachrichtigung über Entscheidungen zu Anmeldungen.** Wird eine Anmeldung zu einem Termin oder einer Terminreihe bestätigt oder abgelehnt, bekommen die Terminverantwortlichen keine Benachrichtigung mehr. Das Mitglied wird weiterhin benachrichtigt, und die Anmeldeliste zeigt die Entscheidung.
- **Der Zähler der Wartelisten zeigt neue Einträge.** Die Zahl neben „Wartelisten“ zählt die wartenden Einträge, die man noch nicht angesehen hat, bis man die Liste öffnet. Nach dem Update zählen alle wartenden Einträge einmal als neu.
- **Lückentexte werden als ein Satz geschrieben.** Jedes Lückenwort steht in eckigen Klammern an seiner Stelle, etwa „Ein C-Schlauch ist [15 Meter] lang.“, und der Editor zeigt eine Vorschau mit nummerierten Lücken. Die Antworten ergeben sich aus dem Satz, Lücken und Antworten passen also immer zusammen. Lückentexte tragen den festen Titel „Ergänze den Lückentext.“, und der Katalog listet sie mit ihrem Satz. Bestehende Lückentexte werden beim Update umgeschrieben, dabei zählt eine Folge von Unterstrichen jeder Länge als eine Lücke. Eine Lücke ohne Antwort erscheint als [?] und muss ausgefüllt werden, bevor die Frage wieder gespeichert werden kann.

### Fehlerbehebungen

- **Stücke der falschen Art ließen sich einer Ausleih-Anfrage zuweisen.** Beim Zuweisen von Hand bot die Auswahl jedes freie Stück des Inventars an, egal welche Art die Anfrage wollte. Jetzt stehen nur Stücke dieser Art zur Wahl, oder das eine genannte Stück.
- **Verliehene Ausrüstung zählte an den falschen Tagen.** Ein Stück, das für eine Ausleihe im nächsten Monat vorgesehen war, ließ sich bis dahin weder ausgeben noch anderweitig verleihen. Ein Stück gilt jetzt nur an den Tagen seiner Ausleihe als weg, verliehene Ausrüstung bis zur Rückgabe. Eine Sperrzeit auf einem Inventar oder der ganzen Wache ließ die betroffenen Stücke trotzdem einer Anfrage an den gesperrten Tagen zuweisen. Solche Stücke bleiben jetzt außen vor, von Hand wie beim Genehmigen. Ausleihen, Sperrzeiten und die Ausrüstung für Termine zählten ihre Tage außerdem in UTC, sodass Ausrüstung kurz nach Mitternacht noch dem Vortag angerechnet werden konnte. Tage laufen jetzt von Mitternacht bis Mitternacht in der Zeitzone der Wache.
- **Ablehnungen beim Verleih wurden als fehlende Antwort angezeigt.** Lehnte eine verleihende Wache auf einem anderen Server eine Anfrage oder einen Schritt ab, etwa eine Anfrage nach Ausrüstung, die sie nicht anbietet, zeigte die Seite, die Partnerwache habe nicht geantwortet. Jetzt erscheint ihr Grund, wie bei einer Partnerwache auf demselben Server.
- **Die Notiz einer Ausleih-Anfrage kam nicht an.** Die Notiz aus dem Anfrageformular erreichte die verleihende Wache nie. Die Notiz der Anfrageliste kommt jetzt als erste Nachricht jeder Anfrage an.
- **Ein zweiter Ort fehlte in Kalendereinträgen.** Hatte ein Termin einen Ort und einen Treffpunkt, zeigten Kalenderabos nur einen davon, der andere fehlte ganz. Der andere Ort steht jetzt in der Beschreibung des Eintrags, in jeder Einstellung des Abos.
- **Einzelne Termine in Kalenderabos standen in UTC.** Im persönlichen und im öffentlichen Abo standen einmalige Termine in UTC, während Serien schon die Zeitzone der Wache trugen. Einmalige Termine stehen jetzt ebenfalls in der Zeitzone der Wache, mit Sommer- und Winterzeit, wie sie an ihrem Datum gilt.
- **Stunden auf gedruckten Anwesenheitslisten im falschen Zahlenformat.** In manchen Fällen standen die Stunden auf gedruckten Anwesenheitslisten und Berichten bei einer englischsprachigen Wache mit Dezimalkomma oder bei einer deutschsprachigen mit Dezimalpunkt. Die Stunden folgen jetzt der Sprache der Wache, wie schon im Tabellenexport.
- **Die Inventarseite sprang nach oben.** Nach jeder Änderung an einem Gegenstand wurde die ganze Liste neu geladen, und die Stelle darin ging verloren. Die Seite bleibt jetzt beim Aktualisieren, wo sie war.
- **Zeilen der Termin-Felder standen versetzt.** In den Termin-Feldern eines Termins, einer Vorlage oder einer Terminreihe begannen Name, Wert und Typ jeder Zeile je nach Feldtyp an anderer Stelle. Die Zeilen teilen sich jetzt feste Spalten, sodass Namen, Werte und Typen untereinander stehen.
- **Beschaffungen in externen Inventaren brachten Stücke der Wache.** Wurde eine Beschaffung in einem Inventar, das nur Material des Trägers enthält, als erledigt markiert, entstand ein Stück im Besitz der Wache. Das Stück gehört jetzt dem Träger und bleibt bei der Wache.
- **Ein Tab konnte in der Wache eines anderen Tabs arbeiten.** Waren zwei Tabs in verschiedenen Wachen offen, lud oder speicherte der ältere Tab in manchen Fällen Daten in der Wache, die im anderen Tab zuletzt gewählt wurde, obwohl er noch seine eigene zeigte. Jeder Tab behält jetzt seine eigene Wache.
- **Manche Mails zeigten eine falsche Gültigkeit ihres Links.** Die Mails zum Zurücksetzen des Passworts, zum Einrichten eines neuen Kontos und zu einem angenommenen Wachenantrag zeigten eine feste Zahl an Stunden statt der Gültigkeit, die die Instanz festlegt. Sie zeigen jetzt, wie lange der Link tatsächlich gültig ist.
- **Die Zahlen in der Seitenleiste blieben stehen.** Die Zahlen neben den Einträgen der Seitenleiste wurden nur auf manchen Seiten neu gelesen und zeigten oft einen alten Stand, bis die Seite neu geladen wurde. Jetzt folgen sie ihren Listen nach jeder Änderung und bei jedem Seitenwechsel. Dazu kommen ein Abgleich, sobald der Tab wieder sichtbar wird, und einer pro Minute.
- **Checklisten ohne Auswahl blieben leer.** Eine Checkliste, bei der keine Rollen, Gruppen, Merkmale oder Personen gewählt wurden, bekam keine Mitglieder. Eine solche Liste umfasst jetzt alle Mitglieder der Wache, und bestehende Listen füllen sich beim nächsten Auffrischen.
- **Der Bildfrage in der Demo fehlte das Bild.** In der Demo verlangte die Bild-und-Text-Frage des Showcase-Katalogs, ein Bild zu beschreiben, das nie angezeigt wurde. Jetzt zeigt sie einen Verteiler, der benannt werden soll.
- **Lückentexte zeigten im Test keine Wortliste.** Ein Lückentext mit Auswahlliste bot beim Schreiben eines Tests nur leere Textfelder an. Jede Lücke bietet die Liste wieder an, in derselben Reihenfolge wie auf dem gedruckten Bogen.
- **Ein Quiz-Katalog sprang nach einer Änderung nach oben.** Beim Löschen oder Speichern einer Frage leerte sich die ganze Katalogseite, während sie neu lud, und die Stelle in einer langen Liste ging verloren. Die Seite bleibt jetzt beim Neuladen, wo sie war.
- **Föderationspartner schienen eine alte Ember-Version zu nutzen.** Die Partnerliste zeigte eine Nummer, die wie die installierte Ember-Version aussah, aber die Version des Föderationsprotokolls war. Zwei aktuelle Instanzen zeigten sich dadurch gegenseitig mit einer älteren Version an. Die Nummer ist jetzt als Protokollversion beschriftet. Aufgeklappt zeigt sie das Grundprotokoll und jede geteilte Funktion mit dem Stand des Partners neben dem eigenen, Abweichungen sind rot markiert.

## v26.26.5

Wer sein Passwort über den Link in einer Mail festlegt, hat damit auch seine Adresse bestätigt und kann sich gleich anmelden.

### Fehlerbehebungen

- **Manche Mitglieder konnten sich nach dem Festlegen ihres Passworts nicht anmelden.** In manchen Fällen legte ein Mitglied sein Passwort über den Link in der Einrichtungs- oder Zurücksetzungsmail fest, und die Anmeldung wurde trotzdem abgelehnt, weil die Adresse als unbestätigt galt. Ein solcher Link bestätigt die Adresse jetzt, und wo sie noch unbestätigt ist, schickt die Anmeldeseite auf Wunsch eine neue Bestätigungsmail.

## v26.26.4

Personen, die schon zu einer anderen Wache derselben Instanz gehören, lassen sich über den Mitgliederimport aufnehmen.

### Fehlerbehebungen

- **Der Mitgliederimport überging Personen anderer Wachen.** Eine Zeile, deren Adresse zu jemandem an einer anderen Wache derselben Instanz gehörte, wurde übersprungen, und die Person ließ sich nicht mit ihren Angaben importieren. Jetzt wird die Zeile mit allen Angaben übernommen, und die Person mit dieser Adresse wird gebeten, ihr Konto zu verknüpfen.
- **Das Speichern der Gruppen eines Mitglieds wurde manchmal abgelehnt.** In manchen Fällen ließen sich die Gruppen eines Mitglieds nicht speichern, weil eine von einer Regel gefüllte Gruppe das Mitglied erst nach dem Öffnen der Seite aufgenommen hatte. Gruppen, die eine Regel füllt, bleiben beim Speichern jetzt der Regel überlassen.
- **Beim Öffnen eines Termins erschien der Fehler G-026.** An Wachen mit ausgeschalteter Anwesenheit erschien beim Öffnen eines Termins für alle, die Termine verwalten, zusätzlich der Fehler G-026. Der Termin selbst wurde angezeigt, der Fehler erscheint jetzt nicht mehr.
- **Ein Mitglied als ehemalig zu markieren blieb manchmal ohne Wirkung.** Wurde der Button direkt nach dem Öffnen der Mitgliederseite angeklickt, markierte die Bestätigung im Dialog das Mitglied nicht als ehemalig. Die Bestätigung wirkt jetzt, egal wie schnell der Dialog geöffnet wurde.

## v26.26.3

Importierte Daten werden gelesen, egal was Tag, Monat und Jahr trennt.

### Fehlerbehebungen

- **Daten mit dem Monat vorne wurden beim Import abgelehnt.** Ein Tag wie 03-16-60, mit dem Monat vorne und mit Bindestrichen oder Punkten, wurde weder im Mitgliederimport noch beim Anlegen von Terminen aus einer Datei gelesen. Das Datumsformat ist jetzt eine Reihenfolge von Tag, Monat und Jahr, und Punkte, Bindestriche und Schrägstriche werden gleich gelesen.

## v26.26.2

Beim Import einer Datei wird das Datumsformat an allen Daten einer Spalte erkannt, und der Mitgliederimport bietet eine Auswahl des Datumsformats.

### Verbesserungen

- **Datumsformate beim CSV-Import.** Der Mitgliederimport und das Anlegen von Terminen aus einer Datei erkennen das Datumsformat an allen Daten einer Spalte, so wird 13/04/27 als 13. April gelesen. Tage mit Bindestrichen und mit Schrägstrichen in der Reihenfolge Tag, Monat, Jahr lassen sich als Format wählen. Der Mitgliederimport bietet dieselbe Auswahl des Datumsformats wie der Terminimport.

### Fehlerbehebungen

- **Datumsangaben im Mitgliederimport wurden nicht erkannt.** Ein Tag mit Bindestrichen oder zweistelliger Jahreszahl, etwa 11-04-24, wurde weder als Eintrittsdatum noch als Datumsfeld übernommen. Solche Angaben werden jetzt gelesen, und eine zweistellige Jahreszahl eines Mitglieds liegt nie in der Zukunft.

## v26.26.1

Markdown-Dateien lassen sich per Hochladen und per Import ins Wiki übernehmen. Die Probezeit auf der Warteliste lässt sich wieder starten. Felder einer Terminreihe füllen die Anwesenheitsliste jedes ihrer Termine aus.

### Fehlerbehebungen

- **Markdown-Dateien kamen nicht ins Wiki.** Der Import einer Markdown-Datei wurde abgelehnt, und eine hochgeladene wurde kein Artikel. Beide Wege machen daraus jetzt denselben Artikel, der sich gleich bearbeiten lässt.
- **Die Probezeit auf der Warteliste ließ sich nicht starten.** Die Rückfrage lud die Adressen für die E-Mail ohne Ende, und ihr Knopf blieb gesperrt. Beim Ausscheiden eines Eintrags passierte dasselbe. Die Adressen erscheinen jetzt, und der Schritt lässt sich bestätigen.
- **Felder der Terminreihe kamen nicht auf die Anwesenheitsliste.** Der Editor der Terminreihe bot nur die üblichen Felder an und keines der Anwesenheitsvorlage, sodass sich kein Feld an die Liste binden ließ. Die Felder der Vorlage lassen sich jetzt übernehmen, und jeder Termin trägt sie mit seinen eigenen Werten in seine Liste ein.
- **Ein Feld stand doppelt zum Hinzufügen bereit.** Hatte die Anwesenheitsvorlage ein Feld mit dem Namen eines Schnellfelds, etwa „Thema“, erschien der Knopf dafür zweimal. Es bleibt nur der Knopf der Anwesenheitsvorlage, und das Feld füllt die Liste aus.

## v26.26.0

Benachrichtigungen und Nachrichten kommen als Push-Benachrichtigung aufs Handy und auf den Computer, auch wenn Ember geschlossen ist. Gruppen und Tags füllen sich auf Wunsch selbst nach Regeln über Profilantworten, Alter und Mitgliedschaft, etwa mit allen, deren JuLeiCa in den nächsten zehn Monaten abläuft. Volle Termine und Terminreihen setzen weitere Anmeldungen auf eine Nachrückliste, und wer vorne steht, rückt nach, sobald ein Platz frei wird.

### Neue Funktionen

- **Orte von Terminen auf der Karte.** „Ort“ und „Treffpunkt“ legen jetzt Ortsfelder an, und „Auf der Karte“ neben einem Ort öffnet eine Karte, auf der seine Markierung gefunden, korrigiert oder entfernt wird. Die Markierung gilt für jeden Termin, der denselben Ort nennt, und die Terminseite zeigt sie auf einer kleinen Karte mit einem Link zu OpenStreetMap.
- **Push-Benachrichtigungen auf Handy und Computer.** Benachrichtigungen und Chatnachrichten erscheinen auf Handy oder Computer, auch wenn Ember geschlossen ist. Push wird je Gerät unter Profil → Benachrichtigungen erlaubt. Eine Spalte „Push“ legt dort fest, welche Arten gepusht werden, und Geräte lassen sich testen und entfernen. Betreiber müssen nichts einrichten: Zugestellt wird über die Push-Dienste der Browserhersteller, und in den Einstellungen der Verwaltung lässt sich Push für die ganze Instanz abschalten. Die Datenschutzerklärung bekommt einen Abschnitt dazu.
- **Nachrückliste für volle Termine.** Sind alle Plätze eines Termins vergeben, kommen weitere Anmeldungen auf eine Nachrückliste. Wird ein Platz frei, rückt die erste Person von selbst nach und bekommt Bescheid. Wer den Termin betreut, sieht die Liste in ihrer Reihenfolge, sortiert sie um, lässt jemanden von Hand nachrücken und legt fest, ob sie nach Anmeldezeit oder nach Fairness-Punkten geht.
- **Alternativen und Plätze in Terminreihen.** Ein Block einer Terminreihe kann neben dem Mindestwert einen Höchstwert haben, so bietet „genau einer von zwei“ Alternativen zur Wahl. Terminreihen legen Plätze pro Termin fest, ein Termin kann eigene haben, und ein voller Termin ist markiert, damit Mitglieder die freie Alternative wählen oder auf der Nachrückliste warten.
- **Gruppen und Tags nach Regel.** Eine Gruppe oder ein Tag kann die Mitglieder aus einer Regel nehmen, die Profilantworten, Alter, Mitgliedschaft und andere Gruppen oder Tags prüft. Mitglieder kommen und gehen von selbst, wenn sich Antworten ändern oder ein Datum näher rückt, und eine Vorschau zeigt vor dem Speichern, wen eine Regel aufnimmt.

### Verbesserungen

- **Chats bearbeiten und moderieren getrennt vergeben.** Die Chats der Wache zu führen und sie zu moderieren sind jetzt zwei eigene Berechtigungen, so lassen sich Meldungen bearbeiten, ohne Chats anlegen oder schließen zu dürfen. Wer die Wachenchats verwalten durfte, behält beides.
- **Klarere Benachrichtigungseinstellungen.** Hat eine Wache weder einen eigenen E-Mail-Versand noch einen, den die Instanz mit ihr teilt, fehlen der Schalter und die Spalte für E-Mails. Stattdessen erscheint ein Hinweis, dass Benachrichtigungen nicht per E-Mail kommen können. Überlässt eine Wache die Versandzeiten der Instanz, steht dabei, wie oft die Instanz sie verschickt.
- **Adresssuche für die Wache und in der Demo.** „Auf der Karte finden“ in den Standort-Einstellungen setzt die Markierung auf die eingetippte Adresse. Ein Hinweis erscheint, wenn nur die Straße oder der Ort gefunden wurde. Gespeichert wird erst mit dem Standort. Eine Demo-Instanz sucht Adressen von Anfang an über den öffentlichen Photon-Server, abschalten lässt sich das unter Einstellungen → Karten.
- **Anmeldungen leichter bearbeiten.** Auf der Seite der Anmeldungen bleiben die Absagen zu einem Termin eingeklappt, bis sie geöffnet werden. Geöffnet zeigen sie, wer wann abgesagt hat, ohne die Rangfolge für Plätze. Wer schon einen Platz hat, wird erst nach einer Nachfrage abgelehnt. Nach dem Bestätigen oder Ablehnen erscheint eine kurze Meldung.
- **Üblicher Port für den Mailserver.** Die Mail-Einstellungen nennen den üblichen Port zur gewählten Verschlüsselung und weisen auf einen Port hin, der nicht dazu passt. Gespeichert wird der Port trotzdem so, wie er eingetragen ist.
- **Mitglieder von Partnerwachen beantworten Fragen und erfahren Entscheidungen.** Wer sich als Mitglied einer Partnerwache für einen geteilten Termin anmeldet, beantwortet seine Fragen, und die Antworten stehen bei der Anmeldung. Vor dem Anmelden ist zu sehen, ob der Termin voll ist; dann geht es auf die Nachrückliste. Eine Nachricht kommt, wenn die ausrichtende Wache die Anmeldung bestätigt, ablehnt, auf die Nachrückliste setzt oder nachrücken lässt. Dieselbe Nachricht kommt, wenn die eigene Wache sie bestätigt.
- **Terminreihen leichter finden und bearbeiten.** Die Terminübersicht hat einen Reiter mit allen Terminreihen, ihrem ersten und letzten Termin, ihren Anmeldungen und ob sie abgesagt sind. Im Editor der Terminreihe zeigt jeder Termin Datum mit Beginn und Ende und führt zu seinem eigenen Editor. Ein abgesagter Termin ist dort markiert. Eine neue Terminreihe lässt sich gleich beim Anlegen mit Partnerwachen teilen.
- **Mehrere Termine übernehmen die ganze Vorlage.** Plätze, Reihenfolge der Nachrückliste, Fragen, Erinnerungen, Mindestanzahl, Anmeldeschluss, Dokumente, Dateien und Teilen einer Vorlage kommen jetzt bei jedem auf einmal angelegten Termin an. Was eine Vorlage nicht mitgeben kann, steht auf der Seite.
- **Ruhigere Formulare für Termine.** Die Formulare von Terminen, Terminreihen und Vorlagen zeigen das Wichtigste und klappen den Rest in Abschnitte ein. Jeder Abschnitt zeigt in einer Zeile, was eingestellt ist, und öffnet sich von selbst, wenn darin etwas Aufmerksamkeit braucht. Fragen stehen immer im Formular. Wer eine hinzufügt, schaltet damit die Anmeldung ein, und sie bleibt an, solange es Fragen gibt. Dateien lassen sich hinzufügen, während ein Termin oder eine Terminreihe noch angelegt wird.
- **Eine Kopfzeile für Termin- und Terminreihenseite.** Beide Seiten haben Zurück, Bearbeiten und ein Menü mit Absagen und Löschen. Auf dem Handy bleiben die Knöpfe in einer Zeile. Ein Termin lässt sich auf seiner eigenen Seite löschen, und in der Rückfrage steht, was mitgelöscht wird. Die Terminseite hat für alle, die Anwesenheit erfassen, einen Reiter Anwesenheit.
- **Anmeldeschluss vor Beginn.** Termine und Terminreihen schließen die Anmeldung zu einem festen Zeitpunkt oder eine gewisse Zeit vor Beginn, auf die Minute genau oder um Mitternacht. Vorlagen geben die Zeitspanne weiter, und wiederkehrende Termine schließen und erinnern für jeden Termin einzeln.
- **Offene Antworten auch bei wiederkehrenden Terminen.** Die Übersicht listet nicht nur einmalige Termine, sondern auch jedes Datum eines wiederkehrenden Termins, das noch auf eine Antwort wartet, und führt zu diesem Datum.
- **Plätze für Partnerwachen bei Terminreihen.** Eine geteilte Terminreihe kann eine Partnerwache selbst über ihre Anmeldungen entscheiden lassen, auf Wunsch mit einer festen Zahl an Plätzen für die ganze Terminreihe. Das ging bisher nur bei geteilten Terminen.
- **Rückweg für ein schon verschicktes Teil.** Wird ein Tausch abgebrochen, dessen altes Teil schon unterwegs oder wieder beim Träger ist, lässt sich der Rückweg planen. Eine neue Ausgabe bringt dann genau dieses Teil zurück zum Mitglied.
- **Ersatz für einen Tausch bestellen.** Liegt nichts in der gewünschten Größe im Lager, kann ein Tausch stattdessen auf eine Bestellung warten und ist in der Liste als bestellt markiert. Das gelieferte Teil wird zum Ersatz, und wird der Tausch abgebrochen, bleibt die Bestellung als eigene Beschaffung bestehen.

### Änderungen

- **Mitgliedsseite: Zurück zum Ausgangspunkt, Ausgaben geplant.** Der Zurück-Knopf führt dorthin, wo die Seite geöffnet wurde, etwa zur Tabelle eines Inventars. Direkt aufgerufen führt er weiter zur Mitgliederliste. Im Inventar-Tab wird ein Teil standardmäßig für das Mitglied vorgemerkt statt sofort übergeben. Was jede Auswahl bewirkt, steht hinter einem Info-Symbol daneben.
- **Karteneinstellungen unter Einstellungen, mit Photon als Adresssuche.** Die Seite der Verwaltung für Kartenkacheln und Adresssuche steht unter Einstellungen statt unter Monitoring, unter `/admin/settings/maps`. Sie bietet Photon als einzige Adresssuche, mit dem öffentlichen Server, solange keine eigene Serveradresse eingetragen ist. Nominatim, LocationIQ und Geoapify entfallen. Eine Instanz, die einen davon gewählt hatte, hat keine Adresssuche, bis Photon gewählt wird. Die Datenschutzerklärung bekommt einen Abschnitt dazu.
- **Benachrichtigungen per E-Mail sind von Haus aus eingeschaltet.** Mitglieder ohne eigene E-Mail-Einstellung bekommen Benachrichtigungen per E-Mail, sobald die Wache oder die Instanz E-Mails versenden kann, und zwar für jede Art. Bestehende E-Mail-Einstellungen bleiben, wie sie waren.
- **Antwortadresse oben in den Mail-Einstellungen.** Die Antwortadresse steht nicht mehr im Kasten zu den Mailanbietern der Instanz, sondern ganz oben auf der Seite, weil sie für alle Mails der Wache gilt.
- **Ein Wort für jeden Begriff der Anmeldung.** Die Bezeichnungen bei Terminen und Terminreihen sind vereinheitlicht: Plätze, Anmeldeschluss, bestätigen und „Wer sich anmelden darf“. Wiederkehrende Termine heißen überall gleich.
- **Offene Anmeldungen bleiben und werden an einer Stelle entschieden.** Anmeldungen, die noch auf Bestätigung warten, werden beim Anmeldeschluss nicht mehr abgelehnt. Wer den Termin betreut, bekommt je Termin einen Hinweis und entscheidet wie bisher. Die offenen Anmeldungen führen jede Terminreihe mit wartenden Anmeldungen einmal auf und verweisen auf sie. Die Zahl in der Seitenleiste zählt jede solche Anmeldung einmal.
- **Termine mit Partnerwachen teilen.** Das Teilen von Terminen mit einer Partnerwache auf einem anderen Server ruht, bis beide diese Version haben. Wird ein Termin oder eine Terminreihe nicht mehr mit einer Partnerwache geteilt, fällt auch die Vereinbarung über ihre Plätze weg. Wird wieder geteilt, entscheidet zunächst wieder die ausrichtende Wache über jede Anmeldung.
- **Statistiken unter Monitoring.** Die Statistikseite einer Wache steht unter Monitoring, unter `/station/monitoring/statistics`. Die Statistikseite der Verwaltung steht ebenfalls dort, unter `/admin/monitoring/statistics`. Beide Dashboards sind wieder eine einzelne Seite.
- **Mindestanzahl ab Mitternacht geprüft.** Die Mindestanzahl einer Terminreihe wird ab Mitternacht die eingestellte Zahl an Tagen vor ihrem ersten Termin geprüft, auch wenn dieser abgesagt ist, so wie schon bei einzelnen Terminen.

### Fehlerbehebungen

- **Plätze wurden nicht eingehalten.** Ein Termin konnte mehr Anmeldungen aufnehmen, als er Plätze hat, denn die Plätze wurden angezeigt, aber nie geprüft. Auch Plätze und Mindestanzahl, die beim Anlegen mehrerer Termine auf einmal eingetragen wurden, wurden nicht gespeichert. Anmeldungen über die Plätze hinaus kommen jetzt auf die Nachrückliste. Jeder Termin bekommt Plätze und Mindestanzahl mit.
- **Anmeldezahlen bei kommenden Terminen verrutschten.** In manchen Fällen standen die Anmeldezahlen eines Termins mit einer langen Zeile in der Beschreibung unter dem Text statt daneben. Die Beschreibung bricht jetzt um, sodass die Zahlen daneben bleiben, wo Platz ist.
- **Zustimmung nach Änderungen doppelt abgefragt.** Nach einer Änderung der Datenschutzerklärung oder der Nutzungsbedingungen galt die Zustimmung auf der Anmeldeseite nicht für das Konto, sodass dieselbe Frage direkt nach der Anmeldung noch einmal kam. Eine Zustimmung vor der Anmeldung gilt jetzt auch für das Konto.
- **Installieren wurde nicht immer angeboten.** In manchen Fällen startete der Hintergrundteil von Ember nicht, sodass der Browser die Installation nicht anbot und gespeicherte Dateien sich im Browser öffnen konnten. Er startet jetzt mit jeder Seite.
- **Rückmeldeadresse beim eigenen Mailserver.** Die Mail-Einstellungen boten auch für einen eigenen Mailserver eine Adresse für Zustellrückmeldungen an, obwohl er keine schickt. Dort wird sie nicht mehr angezeigt.
- **Berechtigung für Wachenchats ohne Symbol.** In der Rechteauswahl stand „Wachenchats verwalten“ als einzige Gruppe ohne Symbol. Jetzt hat sie eines wie die anderen.
- **iPhones als Mac unter den Anmeldungen.** Die Liste der Anmeldungen zeigte ein iPhone als Mac mit dem Symbol für Apple-Rechner. Jetzt steht dort iOS.
- **Schließen einer Frage konnte sie löschen.** In einer Liste von Fragen lag nach dem Schließen einer geöffneten Frage ihr Löschknopf genau unter dem Mauszeiger, so dass ein Doppelklick auf den Pfeil die Frage löschen konnte. Der Pfeil bleibt jetzt am Ende der Zeile, der Löschknopf steht mit Abstand davor.
- **Fehler beim Laden sahen aus wie leere Listen.** In manchen Fällen erschienen Fragen, Erinnerungen, das Teilen, Anmeldungen von Partnerwachen oder die Auswahl der Terminreihen leer, wenn sie sich nicht laden ließen. Speichern entfernte dann Fragen, Erinnerungen oder das Teilen. Jetzt zeigt die Seite, dass das Laden fehlgeschlagen ist, und der Editor zeigt kein Formular.
- **Abgesagte Termine wirkten auf der Übersicht offen.** In manchen Fällen zeigte die Übersicht ein abgesagtes Datum eines wiederkehrenden Termins wie ein normales Datum. Es ist jetzt als abgesagt markiert und bietet keine Abmeldung an.
- **Ankündigungen zu Mindestanzahl und Anmeldeschluss stimmten nicht.** Der Satz zur Mindestanzahl nannte den Tag der Prüfung als letzten Anmeldetag. In manchen Fällen wurde ein Anmeldeschluss, der nach seiner Erinnerung oder seinem Hinweis verschoben wurde, kein zweites Mal angekündigt. Der Satz nennt jetzt den Tag davor. Erinnerung und Hinweis richten sich nach dem Anmeldeschluss, wie er gerade gilt.
- **Geplante Ausgabe fragte erneut nach dem Teil.** Wurde eine Ausgabe mit einem schon ausgesuchten Teil geplant, verlangte der Schritt der Übergabe trotzdem ein Teil und konnte das ausgesuchte nicht anbieten. Der Schritt beginnt jetzt mit dem geplanten Teil, das bestätigt oder gegen ein anderes freies getauscht werden kann.
- **Ausrüstung eines Mitglieds unvollständig angezeigt.** Der Inventar-Tab eines Mitglieds zeigte keine Ausrüstung, die ein laufender Vorgang ihm bald bringt. Die eigene Inventarseite eines Mitglieds zählte ein für einen laufenden Tausch abgegebenes Stück als fehlend und zeigte keine Ausrüstung, die unterwegs war. Wer Vorgänge sehen darf, findet solche Teile jetzt mit einem Link zum Vorgang in ihrem Inventar. Die eigene Inventarseite zählt jetzt wie die Wache und zeigt Ausrüstung, die unterwegs ist.
- **Ausrüstung ließ sich nutzen, obwohl sie vergeben war.** In manchen Fällen erschien ein vermisstes, in einem laufenden Vorgang steckendes oder für eine Ausleihe vorgesehenes Stück in den Listen wie frei. Es ließ sich trotzdem ausgeben, verleihen, verschieben oder löschen. Ein Stück in einem Vorgang trägt jetzt ein Abzeichen, das zum Vorgang führt, und die Listen bieten nur Stücke an, die sich ausgeben lassen. Solche Aktionen werden mit einer Begründung abgelehnt, und die Selbstauskunft bietet sie gar nicht erst an.
- **Beendete Vorgänge hinterließen Stücke am falschen Ort.** Wurde ein Tausch eigener Ausrüstung abgebrochen, nachdem das alte Teil abgegeben war, blieb es im Lager und das Mitglied hatte nichts. Ein Mitglied als ehemalig zu markieren oder einen Tausch auf der Anwesenheitsliste zu entfernen, löschte den Vorgang auch dann, wenn schon Stücke den Besitzer gewechselt hatten. Beim Abbrechen fragt Ember jetzt, ob das alte Teil zurückgehen soll, mit Ja als Vorgabe. Solche Vorgänge werden abgeschlossen und bleiben erhalten, und die Liste bietet das Entfernen nur an, solange noch nichts bewegt wurde.
- **Gemeldete Verluste blieben nicht bestehen.** In manchen Fällen galt ein als vermisst gemeldetes Stück nach der nächsten Änderung wieder als vorhanden, ohne dass es jemand gefunden hatte. Ein vermisstes Stück zählte außerdem weiter zu dem, was ein Mitglied haben soll, sodass keine Lücke zu sehen war. Ein Verlust bleibt jetzt bestehen, bis das Stück als gefunden markiert wird. Die Lücke bietet eine Ausgabe an.
- **Gelöschte Mitglieder behielten ihre Ausrüstung.** Wurde ein Mitglied oder ein Konto gelöscht, blieb seine Ausrüstung zugewiesen und seine laufenden Vorgänge liefen weiter. Jetzt kommt die Ausrüstung vorher zurück ins Lager, und laufende Vorgänge werden abgebrochen.
- **Die Inventarstatistik zählte manche Ausrüstung doppelt.** Das Inventardiagramm zählte ein vermisstes Stück bei einem Mitglied als vermisst und als ausgegeben, und verliehene oder verschickte Ausrüstung als verfügbar. Jetzt zählt jedes Stück einmal, und Ausrüstung, die nicht auf der Wache ist, steht für sich.
- **Die Umschalttaste übersprang nur manche Rückfragen.** Mit gedrückter Umschalttaste entfiel die Rückfrage nur bei manchen Löschknöpfen, und einige Löschungen entfernten gespeicherte Daten ganz ohne Nachfrage. Jetzt überspringt die Umschalttaste jede einfache Rückfrage, und diese Löschungen fragen vorher nach.

## v26.25.2

Das Backend-Image schützt x86-Server vor der Java4Shell-Lücke.

### Sicherheit

- **Schutz vor Java4Shell auf x86-Servern.** Das Backend-Image schaltet auf x86-Rechnern die Prozessorfunktionen der Java-Laufzeit ab, die CVE-2026-114938 betrifft. Server mit ARM sind nicht betroffen und starten wie bisher.

## v26.25.1

Gemeldete Chatnachrichten stehen jetzt unter Monitoring.

### Änderungen

- **Gemeldete Nachrichten unter Monitoring.** Die Seite mit gemeldeten Chatnachrichten ist vom eigenen Eintrag in der Seitenleiste in den Bereich Monitoring gewandert. Wer die Chats der Wache betreut, sieht sie dort ohne die übrigen Zahlen der Wache.

### Fehlerbehebungen

- **Zu hohe Kacheln bei den nächsten Terminen.** Bei manchen Fensterbreiten waren die Termine auf der Übersicht und die Termine der Partnerwachen in der Terminliste weit höher als ihr Inhalt. Sie haben wieder ihre gewohnte Größe.

## v26.25.0

Wer eine Wache teilt, kann sich direkt, in Gruppen und in Chats schreiben, die die Wache für beliebige ihrer Leute eröffnet, etwa eine Gruppe samt ihren Betreuern. Ein einzelner Termin einer Serie oder eine Serie ab einem Termin lässt sich für sich ändern, und beim Speichern können die Betroffenen benachrichtigt werden. Terminreihen wie die Jugendflamme fassen Termine in Blöcke, nehmen eine Anmeldung für alle Termine an und lassen sich mit Partnerwachen teilen. Geteilte Termine mit einer Partnerwache auf einem anderen Server brauchen auf beiden Seiten diese Version.

### Neue Funktionen

- **Nachrichten und Wachenchats.** Mitglieder schreiben sich direkt, in Gruppen oder in Chats, die die Wache für beliebige ihrer Leute eröffnet, etwa eine Gruppe samt ihren Betreuern, mit Erwähnungen, Reaktionen, Meldungen und einer täglichen Mail für Ungelesenes (die Uhrzeit steht in `messages.digestHour`). Leute lassen sich blockieren, Erziehungsberechtigte entscheiden, ob ein Mitglied in ihrer Obhut Nachrichten hat, und Admins schalten Nachrichten für die ganze Instanz ab.
- **Einzelne Termine oder Serien ab einem Datum ändern.** Beim Speichern einer Serie wird gefragt, ob die Änderung für diesen Termin, für diesen und alle späteren oder für alle gilt; die Teile nehmen Anmeldungen und Anwesenheitslisten mit, verweisen aufeinander und zählen in der Statistik als ein Termin. Beim Speichern lassen sich alle Betroffenen mit einer Notiz benachrichtigen, und Partnerwachen geben das weiter.
- **Terminreihen.** Eine Terminreihe wie die Jugendflamme fasst einmalige Termine in Blöcke mit einer Anmeldung für alle und legt Felder, Kategorie, Anwesenheitsliste, Erinnerungen, Dokumente, Dateien und Vereinbarungen einmal für jeden Termin fest. Ihre Seite zeigt Anmeldungen und Anwesenheit pro Block mit Exporten, Kommentaren und Notizen, und eine Terminreihe lässt sich mit Partnerwachen teilen und wird von selbst abgesagt, wenn zu wenige Anmeldungen angenommen sind.
- **Teile des Inventars einzeln abschalten.** Vorgänge, Verleih, Beschaffung, das Selbstprüfen der Ausrüstung und Inventarprüfungen haben unter Wache → Module je einen eigenen Schalter unter dem Inventar. Verbände können jeden Teil ihren Wachen genauso verwehren wie ein ganzes Modul.

### Verbesserungen

- **Kurzprofil von mehr Stellen aus.** Die Namen von Autorinnen und Autoren der Neuigkeiten öffnen das Kurzprofil, und das Kurzprofil hat einen Knopf, um eine Nachricht zu schreiben.
- **Eingeschränkte Termine nennen, für wen sie sind.** In der Liste der kommenden Termine nennt ein Termin, den nur ein Teil der Mitglieder sieht, neben dem Schloss, wer ihn sieht, und weiterhin, wer sich anmelden darf, wo das weniger sind.
- **Neue Anfangszeit beim Speichern sichtbar.** Die Abfrage beim Speichern zeigt, wie viele Angemeldete eine neue Anfangszeit erfahren, jetzt auch bei Serienterminen. Wer zusätzlich über die Änderung benachrichtigt wird, bekommt eine Nachricht statt zwei.
- **Abgeschaltete Module sind überall weg.** Benachrichtigungen, Berechtigungen und Pflichten eines abgeschalteten Moduls wirken nicht mehr, bis es wieder an ist, und gelöscht wird nichts. Auch Partnerwachen und die Öffentlichkeit sehen nichts mehr davon, auch wenn nur der Verband es verwehrt.
- **Mehrere Termine einzeln eintragen.** Neben Zeitplan und Datei-Import lassen sich Termine Zeile für Zeile eintragen, jeder mit Datum, Uhrzeiten und auf Wunsch einem eigenen Titel.
- **Fragen bei der Anmeldung können eine Erklärung tragen.** Wie ein Profilfeld kann eine Frage bei der Anmeldung zu einem Termin oder einer Terminreihe eine kurze Erklärung tragen, die beim Antworten unter der Frage steht.
- **Erste Schritte merken sich, was schon bekannt ist.** Beim Beitritt zu einer weiteren Wache werden erste Schritte, die die Bedienung zeigen und auf einer anderen Wache schon erledigt oder übersprungen wurden, nicht noch einmal gefragt. Schritte, die zur Wache gehören, etwa ihre Profilfragen und Benachrichtigungen, bleiben.
- **Felder können zwei Drittel oder ein Viertel einer Zeile einnehmen.** Neben einem Drittel und der Hälfte kann ein Profil-, Anwesenheits- oder Terminfeld ein Viertel, zwei Drittel oder drei Viertel einer Zeile einnehmen, gewählt mit einem Schieberegler statt aus einer Liste.
- **Termine lassen sich kopieren.** „Kopieren" an einem Termin oder in der Terminliste öffnet einen neuen Termin mit allem aus dem Original, bereit für ein neues Datum. Anmeldungen, Anwesenheit und Kommentare werden nicht kopiert.
- **Fragen können auf eine beliebige Antwort warten.** Eine Profilfrage lässt sich erst zeigen, wenn eine Auswahl- oder Textfrage beantwortet ist, etwa das Ablaufdatum des Führerscheins, sobald eine Klasse gewählt ist. Die Vorlage Führerschein fragt die Klasse als Auswahl aus B, BE, C und CE.
- **Feldgruppen werden als Ganzes ausgewählt.** In der Liste der Profilfragen hat eine Feldgruppe ein Kästchen in ihrer Kopfzeile, das alle ihre Fragen auswählt, und die Fragen darin haben keines. Die Erklärungen auf der Seite der Mitglieder-Konfiguration stehen hinter Info-Symbolen.
- **Unlesbare Anfragen nennen ihr Feld.** Kann der Server einen Wert nicht lesen, den eine Seite geschickt hat, nennt die Meldung jetzt das Feld, an dem er hängen blieb.
- **Das Ende wandert mit dem Beginn.** Wird der Beginn eines Termins, eines Anwesenheitsbogens, eines Formulars oder eines Tests geändert, verschiebt sich das Ende um denselben Betrag, und die Dauer bleibt gleich. Ein Termin an einem anderen Tag braucht kein zweites geändertes Ende mehr.
- **Der Wochentag folgt dem Beginn.** Ein wiederkehrender Termin übernimmt den Wochentag seines Beginns, bis ein anderer Wochentag gewählt wird.
- **Erinnerungen an offene Einladungen.** Eine Familie, die auf eine Einladung von der Warteliste noch nicht geantwortet hat, wird einmal pro Woche erinnert, mit den Terminen, die noch offen sind. Bei Listen mit Mailversand bekommt die Wache eine Benachrichtigung, sobald alle angebotenen Termine ohne Antwort vorbei sind, und der Eintrag zeigt, dass kein Termin mehr offen ist.
- **Anwesenheitsstatus auf Listen zum Unterschreiben.** Eine Liste zum Unterschreiben kann den erfassten Status jeder Person und die Anzahl je Status zeigen. Ein neuer Schalter im Export schaltet das ein.
- **Vergangene Anwesenheiten durchsuchen.** Die Seite der vergangenen Anwesenheiten lässt sich nach Titel oder Vorlage durchsuchen und lädt ältere Listen erst auf Wunsch. Auch die Schnellsuche findet vergangene Anwesenheiten.

### Änderungen

- **Die Einführungstour gehört zu den ersten Schritten.** Die Leiste unten auf der Startseite ist weg. Der Rundgang durch die wichtigsten Bereiche ist jetzt der erste der ersten Schritte, zeigt nur eingeschaltete Bereiche und wird pro Person statt pro Browser gemerkt.
- **Bedingungen bleiben in ihrer Gruppe.** Eine Frage in einer Feldgruppe kann nur hinter einer Frage derselben Gruppe stehen. Hängt eine bestehende Frage von einer außerhalb ihrer Gruppe ab, zeigt ihr Editor das an, und sie braucht bei der nächsten Änderung eine neue Bedingung.
- **Geteilte Termine brauchen auf beiden Seiten diese Version.** Zwischen einer Wache auf dieser Version und einer Partnerwache auf einer älteren auf einem anderen Server funktionieren geteilte Termine, die Anmeldung dazu und ihre Kommentare nicht. Sobald beide 26.25.0 betreiben, geht es wieder.
- **Ein aufgeräumtes Terminformular.** Termine und Terminreihen werden in einem Formular angelegt und bearbeitet, in der Reihenfolge des Ausfüllens, mit Speichern am Ende und Erklärungen hinter einem Info-Symbol. Felder von Terminen und Anwesenheitsvorlagen stehen in einer Zeile, ihre Einstellungen hinter einem Knopf.

### Fehlerbehebungen

- **Die Bildlaufleiste verdeckte Schalter im Fragen-Dialog.** In manchen Fällen lag die Bildlaufleiste des Dialogs zum Anlegen oder Bearbeiten einer Profilfrage über den Schaltern. Der Dialog lässt ihr jetzt Platz.
- **Kurzprofile zeigen nur, was der Lesende sehen darf.** Nach einer Anmeldung als jemand anderes, einem Profilwechsel oder einem entzogenen Recht konnte ein schon geöffnetes Kurzprofil ohne Neuladen der Seite noch private Tags zeigen. Es wird jetzt für die Person neu geladen, die gerade schaut.
- **Wörter statt technischer Werte.** An einigen Stellen erschienen technische Werte statt Wörtern, etwa die Antwort auf eine Einladung von der Warteliste, ein vom Verband abgeschaltetes Modul, die Mitgliedsarten in der Einrichtung der Wache und zugeordnete Werte beim Mitgliederimport, und dem letzten Einrichtungsschritt fehlte sein Hinweis. Alles erscheint jetzt in der Sprache der Oberfläche.
- **Abgeschaltete Module blieben erreichbar.** Seiten eines abgeschalteten Moduls öffneten sich weiter über einen gespeicherten Link, und Dokumente und das öffentliche Wiki blieben offen, wenn nur der Verband sie abgeschaltet hatte. Jede Seite eines abgeschalteten Moduls sagt jetzt, dass dieser Bereich an der Wache ausgeschaltet ist.
- **Zwei Hinweise auf einmal zum Anmeldeschluss.** In manchen Fällen schickte ein Termin, dessen Anmeldeschluss beim Anlegen oder Ändern weniger als einen Tag entfernt lag, zwei Hinweise auf einmal, einen für drei Tage und einen für einen Tag. Jetzt kommt nur noch der nähere, wie bei Terminreihen.
- **Mehrere Termine anzulegen scheiterte oder las Dateien falsch.** Eine Datei mit ungewöhnlich benannter Datumsspalte oder zweistelligem Jahr ergab Termine zum Zeitpunkt des Imports, eine Anmeldefrist ließ das Anlegen ganz scheitern, und die Dateiauswahl war ungestaltet. Dateien werden jetzt so gelesen, wie sie geschrieben sind, unlesbare Zeilen werden genannt, die Frist kommt richtig an, und die Dateiauswahl gleicht den anderen Importen.
- **Namensfarben folgten Gruppenänderungen erst spät.** In manchen Fällen zeigten Namen in Listen und Kommentaren eine neue Gruppen- oder Tagfarbe oder eine neue Gruppenzugehörigkeit nicht, solange sie angesehen wurden. Jetzt übernehmen sie die Änderung, sobald sie gespeichert ist.
- **Fragen innerhalb einer Gruppe lassen sich wieder verschieben.** Eine Profilfrage innerhalb ihrer Gruppe zu verschieben, hatte keine Wirkung, und die Frage sprang an ihren alten Platz zurück. Jetzt bleibt die neue Reihenfolge erhalten, auf jedem Formular, das die Gruppe abfragt.
- **Gleichzeitig geschaltete Module hoben sich auf.** Schalteten zwei Verwaltende kurz nacheinander verschiedene Module um, konnte die zweite Änderung die erste zurückdrehen. Jetzt ändert jeder Schalter nur sein eigenes Modul.
- **Klarere Datums- und Zeitfelder auf dem Handy.** Auf dem Handy öffnete ein Datum mit Uhrzeit erst einen Kalender und dann eine unbeschriftete Uhr, die wie eine Abfrage des Endes wirkte. Tag und Uhrzeit haben jetzt je ein eigenes Feld mit einer eigenen Auswahl.
- **Vergangene Termine konnten noch zugesagt werden.** Die Antwortseite einer Einladung bot auch Termine an, die schon begonnen hatten, und sie ließen sich zusagen. Jetzt stehen dort nur noch Termine, die noch bevorstehen, und eine Einladung kann keinen begonnenen Termin mehr nennen.
- **Angebotene Termine stehen in einem Block.** In der Einladung von der Warteliste und in der Mail mit anderen Terminen stand jede Zeile eines Termins in einem eigenen Kasten, sodass Name, Tag, Uhrzeit und Ort wie einzelne Termine wirkten. Jeder angebotene Termin steht jetzt in einem Kasten.
- **Ehemalige Mitglieder als Nummer gedruckt.** Eine exportierte Anwesenheitsliste zeigte Personen, die die Wache verlassen hatten, als bloße Nummer. Sie stehen jetzt nicht mehr auf der Liste und zählen nicht mit.

## v26.24.2

Terminvorlagen tragen Anmelderegeln, Dateien, Startwerte für den Anwesenheitsbogen und die Freigabe für Partnerwachen. Der Filter "Anmeldung offen" bei den kommenden Terminen zeigt nur noch Termine, für die eine Anmeldung noch möglich ist.

### Verbesserungen

- **Vorlagen tragen Anmelderegeln.** Eine Terminvorlage legt den Anmeldeschluss als Tage und Stunden vor Beginn fest, eine Mindestzahl an Anmeldungen und wie viele Tage vor jedem Termin sie erreicht sein muss, und wie viele Tage vor jedem Termin die Anmeldung schließt. Ein Termin aus der Vorlage übernimmt das und rechnet den Anmeldeschluss von seinem eigenen Beginn aus.
- **Vorlagen tragen Dateien, Feldwerte und Freigaben.** Eine Vorlage hält Dateien aus der Mediathek der Wache, Startwerte für die Felder ihres Anwesenheitsbogens und die Partnerwachen, für die sie freigibt. Termine aus der Vorlage übernehmen all das, die Freigabe allerdings nur, wenn die Person Termine mit Partnerwachen teilen darf.

### Fehlerbehebungen

- **Geschlossene Anmeldungen gelten nicht mehr als offen.** Mit "Anmeldung offen" zeigte die Liste der kommenden Termine auch Termine, deren Anmeldeschluss schon vorbei war. Jetzt erscheinen nur noch Termine, für die eine Anmeldung noch möglich ist.
- **Terminvorlagen formatieren ihre Beschreibung.** Die Beschreibung einer Terminvorlage war ein einfaches Textfeld, während Termine Formatierung bieten. Vorlagen nutzen jetzt denselben Editor.
- **Vorlagen geben ihr Teilnehmerlimit weiter.** Ein Termin aus einer Vorlage kam ohne das Teilnehmerlimit der Vorlage. Das Limit wird jetzt mit den anderen Einstellungen übernommen.

## v26.24.1

Jede Zahl der Übersicht öffnet die passende Liste, fehlgeschlagene E-Mails lassen sich lesen und zur Kenntnis nehmen. Die Verwaltung einer wartenden Wache lässt sich erinnern und wird auch von selbst erinnert. Die Kontenliste filtert über alle Konten. Die Statistik zeigt, wie viele Personen die Instanz täglich nutzen und wie sie wächst, aufgezeichnet ab dieser Version. Knöpfe, die nur zu einer Ablehnung führen konnten, sind verschwunden oder erklären sich. Das Problemprotokoll übersteht einen Neustart, kann Bekanntes stummschalten und zeigt die Logzeilen um ein Problem. Diese Zeilen können auf Wunsch an einen Beacon gehen, Namen und Adressen werden dabei ersetzt.

### Neue Funktionen

- **Nutzung und Wachstum im Verlauf.** Die Statistik zeigt, wie viele Personen die Instanz täglich nutzen und wie Konten, Mitglieder, Wachen und Einträge wachsen, aufgezeichnet ab dieser Version. Personen werden nach Mitgliedstyp gezählt, die Anwesenheit erscheint pro Monat und die Föderation hat einen eigenen Abschnitt.
- **Erinnerungen an die Verwaltung einer Wache.** Der Verwaltung einer wartenden Wache lässt sich die Einladung erneut senden oder eine Erinnerung an die Einrichtung, aus der Wachenliste und von der Seite der Wache. Nach 7 und nach 21 Tagen Wartezeit kommt die Erinnerung auch von selbst, gezählt ab dem Update für Wachen, die schon vorher warteten.

### Verbesserungen

- **Kontenfilter gelten für alle Konten.** Filter und Sortierung der Kontenliste gelten für alle Konten statt nur für die angezeigte Seite, und die Liste lässt sich nach bestätigter Adresse filtern. Die Einrichtungs- oder Bestätigungsmail eines Kontos lässt sich in den Angaben des Kontos erneut senden.
- **Die Zahlen der Übersicht öffnen ihre Einträge.** Jede Zahl der Übersicht öffnet die passende Liste, etwa die unbestätigten Konten oder die Wachen, die auf ihre Einrichtung warten.
- **Fehlgeschlagene E-Mails lassen sich lesen und zur Kenntnis nehmen.** Das Mailprotokoll zeigt jede E-Mail, die nicht angekommen ist, mit ihrem Grund und zählt die Fehler der Wachen je Wache. Zur Kenntnis nehmen beendet die Warnung, und eine E-Mail, die die Instanz aufgegeben hat, lässt sich erneut senden.
- **Eine übersichtlichere Wachenliste.** Wachen zeigen Logo, Stand, Mitgliederzahl und Verwaltung, lassen sich nach Stand filtern und als Kacheln oder als Tabelle zeigen.
- **Monitoring zeigt, was wartet.** Der Eintrag Monitoring in der Seitenleiste zählt offene Probleme, Problemmeldungen und fehlgeschlagene E-Mails, und die Zahl aktualisiert sich beim Wechseln der Seiten.
- **Das Problemprotokoll übersteht einen Neustart.** Warnungen und Fehler werden gespeichert und bleiben, bis sie 30 Tage lang nicht mehr aufgetreten sind, einstellbar mit dem neuen Konfigurationsschlüssel `metrics.problemRetentionDays`. Ein erledigtes Problem, das wieder auftritt, ist wieder offen und zeigt, wie oft es wiederkam.
- **Probleme lassen sich stummschalten.** Ein stummgeschaltetes Problem zählt weiter mit, erscheint aber nie wieder als offen und wird nie von selbst an einen Beacon weitergegeben. Probleme lassen sich auch sofort löschen.
- **Logzeilen um ein Problem.** Wird das Anwendungslog in der Datenbank gespeichert, zeigt ein aufgeklapptes Problem die Zeilen seines Threads von 30 Sekunden davor bis 5 Sekunden danach, die eigene Zeile markiert. Auf Wunsch zeigt es alle Threads und jedes seiner letzten fünf Vorkommen.
- **Probleme können mit ihren Logzeilen an einen Beacon gehen.** Wer ein Problem von Hand sendet, kann die Logzeilen um das Problem mitsenden, und die Vorschau zeigt sie genau so, wie sie die Instanz verlassen. Der neue Beacon-Schalter „Logzeilen automatisch mitsenden“, standardmäßig aus, nimmt sie bei selbst weitergegebenen Problemen mit.
- **Ein Beacon zeigt die mitgesendeten Logzeilen.** Jeder Eintrag seines Fehlerprotokolls zeigt beim Aufklappen die Zeilen, die jede Instanz mitgesendet hat, nach Instanz und Vorkommen.
- **Konsolenlogs, die ein Log-Sammler lesen kann.** Steht die neue Umgebungsvariable `LOG_FORMAT` auf `json`, schreibt das Backend jeden Logeintrag als ein JSON-Objekt auf die Konsole, den Stacktrace darin. Sammler wie Loki behalten den Stacktrace dann bei seiner Zeile, statt jede Zeile einzeln abzulegen.
- **Fehlgeschlagene Datenbankabfragen sagen, was fehlschlug.** Die Logzeile einer fehlgeschlagenen Abfrage enthält den Fehler der Datenbank selbst statt nur „Database query error“.
- **Der gewählte Probetermin in der Warteliste.** Die Warteliste zeigt in einer eigenen Spalte, welchen Termin jemand für die Probe gewählt hat, mit dem Termin und der Uhrzeit, zu der die Person da sein soll, und lässt sich danach sortieren und filtern. Bisher stand er nur auf der Seite des Eintrags.
- **Wer zur Probe kommt, steht am Termin.** Die Seite eines Termins zeigt, wer von der Warteliste diesen Termin gewählt hat, mit Uhrzeit und Warteliste, für alle, die die Warteliste lesen dürfen. Auf Teilnehmerlisten stehen diese Personen nicht.
- **Mitgliedstypen einer Gruppe warnen schon beim Auswählen.** Wer nicht mehr zu den gewählten Typen passt, steht sofort im Formular, und der Knopf zum Speichern nimmt diese Mitglieder aus der Gruppe.

### Sicherheit

- **Weniger Persönliches erreicht einen Beacon.** In allem, was über ein Problem an einen Beacon geht, werden E-Mail-Adressen, IP-Adressen, lange Kennungen, als Einstellung geschriebene Passwörter und Tokens sowie die Namen der Konten dieser Instanz ersetzt. Bisher waren es nur E-Mail-Adressen.

### Änderungen

- **Ablehnungen stehen getrennt von Fehlern.** Bewusst abgewiesene Anfragen stehen im Problemprotokoll unter einem eigenen Filter, die häufigsten oben, ein Eintrag je Seite der Anwendung und Art. Sie zählen nie zu den wartenden Problemen und gehen nie an einen Beacon.
- **Unbekannte Adressen erscheinen nicht mehr im Problemprotokoll.** Anfragen an Adressen, die es in der Anwendung nicht gibt, werden wie bisher beantwortet, aber nicht mehr festgehalten. „Nicht gefunden“ auf einer echten Seite zählt einmal pro Seite statt einmal pro Eintrag.
- **Aus Bestätigen wird Erledigen.** Probleme werden erledigt statt bestätigt, und „Alle erledigen“ gilt für Fehler oder für Ablehnungen, je nachdem, was gezeigt wird.
- **Das Diagramm „Neue Sitzungen pro Tag“ entfällt.** Das Diagramm zählte Anmeldungen und verlor vergangene Tage, sobald Sitzungen endeten. Personen pro Tag ersetzt es.
- **Eine gelöschte Wache nimmt ihr Mailprotokoll mit.** Die E-Mails einer Wache werden mit der Wache gelöscht, statt als E-Mails der Instanz zurückzubleiben.

### Fehlerbehebungen

- **Eine zweite Anwesenheitsvorlage mit gleichem Namen schlug fehl.** Wer eine Anwesenheitsvorlage anlegte oder umbenannte und dabei einen Namen wählte, den eine andere Vorlage der Wache schon trug, bekam einen Fehler. Das wird jetzt mit dem Hinweis abgelehnt, dass der Name vergeben ist.
- **Stacktraces sagten „at“ doppelt.** Jede Zeile eines Stacktraces im Problemprotokoll und im gespeicherten Anwendungslog begann mit „at at“. Jetzt steht es einmal da.
- **Verbände zählten als Wachen, die auf die Einrichtung warten.** Übersicht und Statistik zählten jeden Verband als Wache, die noch eingerichtet werden muss. Sie zählen jetzt nur Wachen.
- **Konten ohne Adresse zählten als unbestätigt.** Konten für Personen ohne E-Mail-Adresse erhöhten die Zahl unbestätigter Konten, obwohl sie nie eine bestätigen können. Sie werden nicht mehr gezählt.
- **Selbsteintragung auch Mitgliedern außerhalb der Auswahl angeboten.** Der Knopf „Eintragen" erschien bei Mitgliederfragen, die auf eine Gruppe, einen Mitgliedstyp oder einen Tag beschränkt sind, auch für Mitglieder außerhalb davon, und der Klick wurde dann abgelehnt. Er erscheint jetzt nur noch für Mitglieder, die sich eintragen dürfen, und nach dem Anmeldeschluss steht dort, dass die Eintragung geschlossen ist.
- **Ja/Nein-Fragen mit abhängigen Fragen ließen sich nicht löschen.** Das Löschen einer solchen Frage oder ein anderer Typ für sie wurde abgelehnt, mit dem Rat, die Seite neu zu laden. Der Dialog nennt jetzt die abhängigen Fragen und kann ihre Bedingung im selben Schritt entfernen, ihre Antworten bleiben erhalten.

## v26.24.0

Die Anwesenheit kann Zeit vor und nach einem Termin gutschreiben, und der Bericht zählt diese Minuten zu den Stunden jeder Person. Die Ausrüstung eines Mitglieds wird auf seiner eigenen Seite aus- und zurückgegeben, und die Seite öffnet mit den Tabs, die jemand sehen darf. Tabs auf den Hauptseiten lassen sich über die Adresse verlinken. Fehlende Ausstattung steht bei der vorhandenen und wird über ein Fenster mit Suche ausgegeben. Bewegungen heißen überall Vorgänge. Auch bei Terminen mit Anmeldung gibt es „Abmelden“, und danach enden die Erinnerungen an die Anmeldefrist. Wer Termine verwaltet, erfährt von jeder neuen Unterhaltung unter einem Termin. Unterschriften lassen sich vor Ort sammeln, von Probemitgliedern und Mitgliedern ohne eigenes Konto, bestätigt mit dem Konto der Person, die sammelt. Vorlagen sagen, für wen sie gedacht sind, überall, wo ein Dokument aus ihnen entsteht. In jedem Ablauf geht es um ein Mitglied, er wird von Gruppen, Mitgliedstypen oder Tags betreut und kann das Mitglied und seine Erziehungsberechtigten ein Dokument unterschreiben lassen.

### Neue Funktionen

- **Vor- und Nachbereitung zählen in der Anwesenheit.** Eine Anwesenheitsvorlage kann ausgewählten Personen nach Mitgliedstyp, Gruppe, Tag oder Name Minuten vor und nach einem Termin gutschreiben, etwa einem Jugendwart, der den Raum herrichtet. Jede Liste übernimmt diese Regeln und kann sie ändern oder eine Person ausnehmen, und Bericht, Ausdrucke und CSV-Export rechnen die Minuten zu den Stunden jeder Person.
- **Unterschriften vor Ort sammeln.** Wer die neue Berechtigung „Unterschriften vor Ort sammeln“ hat, wählt jemanden aus der Liste offener Unterschriften oder erstellt ein Dokument aus einer Vorlage und gibt dann das Gerät zum Lesen, Zustimmen und Unterschreiben weiter. Bestätigt wird mit dem eigenen Konto, und Signaturnachweis und Prüfseite nennen die Zeugin oder den Zeugen neben der Person, die unterschrieben hat.
- **Eingrenzen, von wem gesammelt wird.** Direkt unter der Berechtigung lässt sich festlegen, von welchen Mitgliedern und Probemitgliedern vor Ort gesammelt werden darf, etwa nur von Probemitgliedern oder von einer Gruppe. Ohne Auswahl gilt das für alle.
- **Vor Ort unterschreiben direkt nach dem Erstellen.** Nach dem Erstellen eines Dokuments auf der Seite eines Mitglieds bietet der Schritt zum Anfordern der Unterschriften auch „Vor Ort unterschreiben lassen“ an. Niemand wird benachrichtigt, und das Sammeln vor Ort beginnt gleich beim ersten Feld.
- **Schritte, die ein Dokument unterschreiben lassen.** Ein Schritt einer Ablaufvorlage kann das Mitglied, um das es im Ablauf geht, oder seine Erziehungsberechtigten ein Dokument aus einer Dokumentvorlage unterschreiben lassen. Das Dokument wird erstellt und angefragt, sobald der Schritt an der Reihe ist, und der Schritt hakt sich selbst ab, wenn es unterschrieben, auf Papier bestätigt oder erlassen ist.
- **Zurückgezogene Unterschriften öffnen den Schritt wieder.** Wird das Einverständnis zu einem Dokument zurückgezogen, ist sein Schritt wieder offen. War der Ablauf schon abgeschlossen, erfährt das, wer ihn abgeschlossen hat.
- **In jedem Ablauf geht es um ein Mitglied.** Jeder neue Ablauf nennt das Mitglied, um das es geht. Dieses Mitglied und seine Erziehungsberechtigten sehen die öffentlichen Schritte unter „Über mich“ und unterschreiben die Dokumente bei ihren offenen Unterschriften.
- **Terminverwaltung erfährt von neuen Kommentaren.** Jeder neue Kommentar, der unter einem Termin eine Unterhaltung beginnt, meldet sich bei allen, die Termine verwalten, auch wenn er von einem Mitglied einer Partnerwache kommt. Die Benachrichtigung hat eine eigene Zeile in den Benachrichtigungseinstellungen, und wer im Kommentar erwähnt ist, bekommt nur die Erwähnung.

### Verbesserungen

- **Termine mit Anmeldung lassen sich absagen.** Die Terminseite, die Terminliste und die Übersicht bieten „Abmelden“ an, solange die Anmeldung offen ist. Wer sich abmeldet oder seinen Platz zurückgibt, bekommt keine Erinnerungen an die Anmeldefrist mehr und kann sich wieder anmelden, solange die Anmeldung offen ist.
- **Tabs lassen sich verlinken.** Die Adresse nennt den offenen Tab auf den Seiten von Mitgliedern, Terminen, Tests, Vorlagen und Formularauswertungen. Ein Link oder ein Lesezeichen öffnet so denselben Tab, etwa `/station/members/detail/12#inventory`.
- **Mitgliederseiten öffnen mit den Tabs, die jemand sehen darf.** Jeder Tab auf der Seite eines Mitglieds erscheint für alle, die seinen Inhalt sehen dürfen, und die Seite öffnet, solange einer übrig bleibt. Wer das Inventar sehen darf, aber keine Mitgliederprofile, bekommt die Seite mit dem Tab Inventar.
- **Abläufe starten aus einer Vorlage.** Beim Anlegen stehen zuerst die Vorlagen der Wache zur Wahl, und eine Vorlage fragt nur, um wen es geht und bis wann. Ein leerer Ablauf öffnet weiter das ganze Formular, in dem sich auch eine Vorlage laden und anpassen lässt.
- **Unterschriftsanfragen nennen den Ablauf.** Anfragen, Erinnerungen und offene Unterschriften sagen, zu welchem Ablauf ein Dokument gehört. Zwei Tage bevor ein Ablauf fällig ist, bekommen alle, die eines seiner Dokumente noch unterschreiben müssen, eine weitere Erinnerung.
- **Seiten zeigen ihre Ladeanzeige in der Mitte.** Während eine Seite oder ein Abschnitt lädt, steht das drehende Rad mittig in einer eigenen Zeile statt oben links in der Ecke.

### Änderungen

- **Die Ausrüstung eines Mitglieds steht auf seiner Seite.** Die eigene Seite für das Inventar eines Mitglieds entfällt, und jeder Mitgliedsname im Inventar führt zum Tab Inventar auf der Seite des Mitglieds. Dort gibt es jetzt auch die Ausgabe per Scan, „Alles zurückfordern“ und die Vorgänge des Mitglieds, und die Knöpfe richten sich nach den Inventarrechten statt nach dem Recht, Mitglieder zu bearbeiten.
- **Fehlende Ausstattung steht bei der vorhandenen.** Im Tab Inventar eines Mitglieds erscheint jedes fehlende Teil als Karte bei seinem Inventar statt in einer eigenen Liste darüber. Beim Ausgeben öffnet sich ein Fenster, das die freien Teile dieses Inventars durchsucht, die gewählte Größe zuerst, oder ein neues anlegt.
- **Bewegungen heißen überall Vorgänge.** Oberfläche, Benachrichtigungen, Fehlermeldungen, Dateinamen von Exporten und das Hilfe-Center nennen sie wie die Seitenleiste, aus „Meine Bewegungen“ wird „Meine Vorgänge“.
- **Abläufe werden betreut statt zugewiesen.** Statt einer Liste von Zugewiesenen nennt ein Ablauf, wer ihn betreut: Gruppen, Mitgliedstypen, Tags oder einzelne Personen, und eine Vorlage kann eine Betreuung vorgeben. Bisher Zugewiesene bleiben als einzelne Personen dabei.
- **Abläufe aus den Anmeldungen gibt es pro Person.** „Ablauf aus den Anmeldungen“ legt für jede Person mit Platz einen eigenen Ablauf an, in dem es um sie geht, alle mit derselben Betreuung. Bisher teilten sich alle eine Liste von Schritten.
- **Vorlagen sagen, für wen sie gedacht sind.** „Für wen“ gehört nicht mehr nur zum Selbst-Erstellen, sondern gilt überall, wo ein Dokument aus der Vorlage entsteht: bei der Verwaltung, für mehrere Mitglieder auf einmal, vor Ort, bei Terminen und für die Mitglieder selbst. Angeboten werden nur passende Vorlagen, und beim Erstellen für mehrere Mitglieder stehen die, für die eine Vorlage nicht gedacht ist, als nicht erstellt in der Liste.

### Fehlerbehebungen

- **Erziehungsberechtigte sehen, welche Unterschrift ihre ist.** Unterschreibt ein Kind über das Konto der erziehungsberechtigten Person, stand dasselbe Dokument bei den offenen Aufgaben zweimal mit gleichem Text. Die beiden Karten sagen jetzt, welche das Kind unterschreibt und welche die erziehungsberechtigte Person.
- **Termine von Partnerwachen nach Mitternacht zeigten den Vortag.** In manchen Fällen stand ein Termin einer Partnerwache, der kurz nach Mitternacht beginnt, beim Tag davor, und das An- oder Abmelden konnte scheitern. Das Datum richtet sich jetzt nach der Uhr der Wache, wie bei den eigenen Terminen.
- **Datumsfilter in Tabellen treffen den angezeigten Tag.** In manchen Fällen zeigte eine Tabelle einen Eintrag von kurz nach Mitternacht an einem Tag, während der Datumsfilter ihn dem Vortag zuordnete. Der Filter nimmt jetzt den Tag, den die Tabelle zeigt.

## v26.23.5

Wiederkehrende Termine behalten ihre Uhrzeit, wenn die Uhren umgestellt werden.

### Fehlerbehebungen

- **Wiederkehrende Termine lagen im Winter eine Stunde daneben.** In manchen Fällen zeigte ein im Sommer angelegter wiederkehrender Termin nach der Zeitumstellung die falsche Uhrzeit, auf Anwesenheitslisten, erzeugten Dokumenten, in der Ausrüstungsplanung und in abonnierten Kalendern. Seine Uhrzeit bleibt jetzt das ganze Jahr über nach der Uhr der Wache gleich.

## v26.23.4

Eine Einladung von der Warteliste kann mehrere Termine zur Auswahl anbieten, und die Wache kann der Familie schreiben, wenn sie andere Termine anbietet, die Probezeit startet oder jemanden von der Liste nimmt.

### Neue Funktionen

- **Einladungen bieten mehrere Termine an.** Eine Einladung von der Warteliste kann bis zu fünf Termine mit je eigener Ankunftszeit anbieten, und die Familie wählt auf der Einladungsseite den passenden aus oder sagt, dass keiner passt. Die Wache sieht am Eintrag und in der Benachrichtigung, welcher Termin gewählt wurde.

### Verbesserungen

- **Andere Termine in einem Schritt.** Passen die Termine einer Einladung nicht, ersetzt „Andere Termine anbieten“ sie durch neue mit einer Nachricht, und die Familie bekommt sie per E-Mail oder auf der Seite des Eintrags, ohne dass der Eintrag erst zurück in die Warteliste muss.
- **Die Wache kann der Familie schreiben.** Der Start der Probezeit und das Ausscheiden nehmen eine optionale Nachricht, die der Familie per E-Mail geschickt wird, wenn die Warteliste E-Mails verschickt, und die Nachricht zur Probezeit steht auch auf der Seite des Eintrags, solange die Probezeit läuft. Eingeladene Einträge können jetzt auch direkt ausscheiden.

## v26.23.3

Profile verlangen von Mitgliedern keine Felder mehr, die sie nicht ausfüllen können.

### Fehlerbehebungen

- **Profile führten ein Alter als fehlend auf.** Ein Pflichtfeld, das zu einem Alter, einer Überschrift oder einem Abstand umgestellt wurde, blieb Pflicht, und Mitglieder ohne Wert sahen es auf ihrem Profil unter den fehlenden Feldern, ohne es ausfüllen zu können. Solche Felder sind nun nie Pflicht, und das Profil führt auch keine Felder mehr auf, die das Mitglied nur lesen darf.

## v26.23.2

Die Schnellprüfung der Anwesenheit hält ihre Statusknöpfe bei jedem Mitglied an derselben Stelle.

### Verbesserungen

- **Die Knöpfe der Schnellprüfung bleiben stehen.** In der Schnellprüfung der Anwesenheit stehen offene Tauschvorgänge und Fundsachen eines Mitglieds unter den Knöpfen statt darüber, sodass Anwesend, Abwesend und Abgesagt von Mitglied zu Mitglied an derselben Stelle bleiben. Ein Geburtstag steht weiter beim Namen.

## v26.23.1

Profilfelder lassen sich nur dann anzeigen, wenn eine Ja/Nein-Frage mit Ja beantwortet ist, und zusammengehörige Felder lassen sich gruppieren. Eine offene Beschaffung zeigt, wenn ein passendes Stück bereits im Lager der Wache liegt, und kann es sofort ausgeben. Jeder Tausch fragt auf dieselbe Weise nach dem Grund, mit der aktuellen Größe neben der gewünschten, und die Bereiche der Seitenleiste öffnen sich wieder in einem neuen Tab.

### Neue Funktionen

- **Profilfelder können von einer Ja/Nein-Frage abhängen.** Ein Profilfeld lässt sich so einstellen, dass es nur erscheint, wenn eine gewählte Ja/Nein-Frage desselben Profils mit Ja beantwortet ist, und nur dann Pflicht ist, so wird das JuLeiCa-Ablaufdatum nur bei Personen mit JuLeiCa abgefragt. Wer die Ja/Nein-Frage nicht gestellt bekommt, sieht das Feld wie gewohnt, und die Vorlagen JuLeiCa und Leistungsspange richten das gleich mit ein.
- **Profilfelder lassen sich gruppieren.** Felder, die zusammengehören, etwa eine Adresse, bilden eine Feldgruppe: Sie werden einer Zielgruppe immer gemeinsam gestellt und stehen in jedem Formular zusammen in ihrer Reihenfolge, auf Wunsch unter dem Namen der Gruppe als Überschrift. Vorlagen mit mehreren Feldern legen ihre Gruppe gleich mit an und stellen die Felder nebeneinander, etwa Straße und Hausnummer in eine Zeile, und eine aufgelöste Gruppe behält ihre Felder samt Antworten.

### Verbesserungen

- **Beschaffungen werden aus dem Lager bedient.** Eine offene Beschaffung für ein Mitglied zeigt, wie viele Stücke des bestellten Inventars in der bestellten Größe frei im Lager der Wache liegen. „Aus dem Lager ausgeben“ wählt eines davon, startet die Ausgabe an das Mitglied als Bewegung und markiert die Beschaffung als erledigt.
- **Jeder Tausch fragt gleich nach dem Grund.** Ein Tausch aus einer Bewegung, der Ausrüstung eines Mitglieds, der eigenen Ausrüstung, einer Besitzprüfung oder einer Selbstprüfung bietet zu klein, zu groß, kaputt oder einen anderen Grund in eigenen Worten, mit einer freiwilligen Anmerkung. Jeder Grund wählt eine Größe größer, kleiner oder die gleiche vor, angezeigt neben der aktuellen Größe, und die Wahl lässt sich ändern.
- **Der Eigentümer eines Stücks im gemischten Inventar lässt sich ändern.** Ein Stück eines gemischten Inventars lässt sich beim Bearbeiten der Wache oder dem Träger zuschreiben, solange es im Lager der Wache liegt. Wer in einem gemischten Inventar ein neues Stück ausgibt, wird gefragt, wem es gehört.
- **Anfragen und Verlustmeldungen gehen auch ohne Träger in Ember.** Eine Wache, deren Träger Ember nicht nutzt, kann bei ihm Material anfragen und seine Ausrüstung als vermisst melden, und die Wache bestätigt die Schritte des Trägers selbst.

### Änderungen

- **Die Selbstprüfung hat einen einzigen Tausch-Knopf.** „Passt nicht mehr“ und „Ist kaputt“ an einem Stück der Selbstprüfung sind durch einen Knopf „Tauschen“ ersetzt, der Grund wird in dessen Dialog gewählt.
- **Ausrüstung des Trägers heißt überall gleich.** Ein Stück des Trägers heißt „Träger“, ob der Träger Ember nutzt oder nicht, ohne den Zusatz „nicht in Ember“.

### Fehlerbehebungen

- **Neu ausgegebene Ausrüstung im gemischten Inventar gehörte immer dem Träger.** Ein beim Ausgeben neu angelegtes Stück eines gemischten Inventars wurde dem Träger zugeschrieben, auch wenn es der Wache gehören sollte. Der Eigentümer wird jetzt beim Ausgeben gewählt.
- **Bereiche der Seitenleiste ließen sich nicht in einem neuen Tab öffnen.** Die Bereiche in der Liste aller Bereiche reagierten nicht auf einen Mittelklick oder einen Klick mit gedrückter Zusatztaste. Sie sind jetzt Links, die ihre erste Seite wie jeder andere Link in einem neuen Tab öffnen.

## v26.23.0

Dokumentvorlagen können beim Erstellen nach Angaben fragen, die nicht in den Daten des Mitglieds stehen, etwa nach dem Datum einer Änderung oder welches von mehreren Kästchen zutrifft. Word-Formulare mit Feldern zum Ausfüllen werden zu PDF-Vorlagen in ihrem gewohnten Aussehen. So lässt sich ein Papierformular wie eine Änderungsmeldung direkt in Ember ausfüllen. Ankreuzfelder bestehender PDF-Vorlagen folgen weiter den Daten des Mitglieds und lassen sich jetzt auch von Hand setzen. Familien auf einer Warteliste sind ab dem ersten Tag der Probezeit dabei. Erziehungsberechtigte bekommen ihr Konto mit dem Start der Probezeit, verfolgen sie auf ihrer Übersicht und können sie selbst beenden. Eine Einladung nennt immer einen Termin, zeigt vor dem Senden, wohin die E-Mail geht, und kann eine persönliche Nachricht enthalten.

Die Seitenleiste zeigt einen Bereich auf einmal und bleibt kurz, egal wie viele Module eine Wache nutzt. Jeder Bereich öffnet auf seiner Hauptseite und listet alle seine Seiten, nichts ist mehr nur über den Namen eines Bereichs erreichbar. Der Fuß der Seitenleiste wechselt zwischen Wachen, Verbänden, dem eigenen Konto und der Administration der Instanz, jeweils mit der Zahl dessen, was dort wartet. In der Kopfzeile bleiben die Suche und das Kontomenü, das Hilfe-Center wandert zu den runden Knöpfen unten rechts.

### Neue Funktionen

- **Erziehungsberechtigte sind in der Probezeit dabei.** Beginnt die Probezeit, bekommen die Erziehungsberechtigten des Wartelisteneintrags ein Konto, mit dem sie das Kind von Terminen abmelden und die Probezeit mit den bisherigen Besuchen auf ihrer Übersicht sehen. Dort können sie die Probezeit auch selbst beenden, wobei die dafür angelegten Konten gelöscht werden, sofern sie nicht noch gebraucht werden, und die Wache wird benachrichtigt.
- **Vorlagen fragen beim Erstellen nach.** Eine Vorlage kann nach einem Text, einem Datum, einer Zahl, einem Eintrag aus einer Liste oder einem Kreuz fragen, jeweils in Grenzen wie einem spätesten Tag oder einer Höchstlänge, und druckt jede Antwort dort, wo sie sie nennt. Jede Abfrage kann ihre Antwort aus den Daten des Mitglieds vorschlagen, und beim Selbst-Erstellen und beim Erstellen für viele Mitglieder gilt dann dieser Vorschlag.
- **Word-Formulare werden zu PDF-Vorlagen.** Ein Word-Formular mit Feldern zum Ausfüllen wird zu einer PDF-Vorlage im Aussehen des Originals: Daten des Mitglieds dort, wo die Bezeichnung eines Felds erkannt wird, und eine Abfrage für jedes andere Feld, jede Auswahlliste und jedes Kontrollkästchen, jeweils in Schrift und Größe des Formulars. Eine Schrift, die nicht hochgeladen ist, wird vor dem Umwandeln durch eine gewählte ersetzt, in einer Stärke und Größe, die Aussehen und Zeilen halten, und eine Vorschau zeigt das Original neben dem Ergebnis, beide mit Beispielwerten ausgefüllt.

### Verbesserungen

- **Textfelder behalten ihre Größe.** Ein Textfeld einer PDF-Vorlage kann einen langen Wert in voller Größe drucken und über das Feld hinaus weiterlaufen lassen, statt ihn zu verkleinern. Felder aus Word-Formularen sind von Anfang an so eingestellt.
- **Mehr Schriften in jeder Installation.** Carlito und Caladea setzen Text genau so breit wie Calibri und Cambria, und Open Sans steht für Schriften wie Frutiger ein. Alle drei lassen sich für Briefe und Felder wählen, und beim Import eines Word-Formulars in Calibri, Cambria, Arial oder Times New Roman ist die passende vorgewählt.
- **Einladungen nennen Termin und Empfänger.** Eine Einladung lässt sich erst senden, wenn ein Termin gewählt ist, und der Dialog listet die Adressen, an die die E-Mail geht, oder sagt, dass niemand angeschrieben wird. Die Terminauswahl zeigt neben dem Datum die Uhrzeit.
- **Einladungen enthalten eine persönliche Nachricht.** Eine Nachricht, die beim Einladen geschrieben wird, steht in der E-Mail und auf der Seite, auf der die Einladung beantwortet wird. Die Nachricht zu einer Antwort steht in der Benachrichtigung an die Wache.
- **Offene Anmeldungen stehen nach Datum getrennt.** Unter Termine → Anmeldungen hat jedes Datum eines wiederkehrenden Termins einen eigenen Block mit dem Datum in der Überschrift. Die Liste zeigt, wann sich jemand angemeldet hat, statt des Termindatums.
- **Die Schnellsuche bietet, was die Seitenleiste zeigt.** Die Schnellsuche findet jede Seite der Seitenleiste, die geöffnet werden darf, auch die Boards der Wache und die Schritte der ersten Einrichtung.

### Änderungen

- **Ankreuzfelder lassen sich von Hand setzen.** Die Ankreuzfelder bestehender PDF-Vorlagen sind zu Abfragen geworden, die wie bisher den Daten des Mitglieds folgen, beim Selbst-Erstellen und beim Erstellen für viele Mitglieder also unverändert ankreuzen. Wer ein einzelnes Dokument erstellt, kann jedes Kreuz jetzt setzen oder entfernen.
- **Die Seitenleiste zeigt einen Bereich auf einmal.** Ein geöffneter Bereich ersetzt die Liste und öffnet seine erste Seite, „Alle Bereiche“ oben führt zurück. Eine Seite, die über einen Link, ein Lesezeichen oder die Schnellsuche geöffnet wird, zeigt den Bereich, zu dem sie gehört.
- **Alle Bereiche auf einmal bleiben wählbar.** Unter Konto → Erscheinungsbild lässt sich die Seitenleiste so einstellen, dass sie wie bisher alle Bereiche untereinander zeigt und an Ort und Stelle aufklappt. Die Wahl gehört zum Konto und gilt auf allen Geräten.
- **Jeder Bereich listet seine Hauptseite.** Die Mitgliederliste, die kommenden Termine, die eigenen Dokumente und die anderen Seiten, die früher der Name eines Bereichs öffnete, sind der erste Eintrag ihres Bereichs. Ein Bereich, in dem nur eine Seite übrig bleibt, erscheint als diese Seite.
- **Orte wechseln über die Seitenleiste.** Der Fuß der Seitenleiste zeigt den aktuellen Ort und öffnet eine Liste aller Wachen, Verbände, des eigenen Kontos und der Administration der Instanz, jeweils mit der Zahl dessen, was dort wartet. Der Wachenwechsel und die Knöpfe für Administration, Verband und Wache in der Kopfzeile entfallen.
- **Das Hilfe-Center sitzt unten rechts.** Das Hilfe-Center öffnet sich über einen runden Knopf neben der Fehlermeldung, die Kopfzeile behält nur die Suche und das Kontomenü.

### Fehlerbehebungen

- **Eine Einladung ließ sich mit einem Tastendruck senden.** Der Einladungsdialog öffnete mit ausgewähltem Senden-Knopf, so dass die Eingabetaste die E-Mail sofort verschickte, auch ohne Termin. Der Dialog öffnet jetzt auf dem Termin, und gesendet wird erst, wenn einer gewählt ist.
- **Benachrichtigungsmails zeigen lesbare Beschreibungen.** Die Beschreibung eines Termins kam in Benachrichtigungsmails mit ihren Formatierungszeichen wie Sternchen und Rauten an, und zwar in voller Länge. Sie erscheint jetzt als reiner Text, und eine lange Beschreibung wird gekürzt und bekommt einen Knopf "Weiterlesen".
- **Eine umgezogene Wache zeigte manchen Mitgliedern die ganze Seitenleiste.** In manchen Fällen sahen Mitglieder, die eine in eine andere Installation umgezogene Wache nicht verwalten, neben dem Hinweis auf den Umzug die volle Seitenleiste. Sie sehen jetzt nur den Hinweis.
- **Die Schnellsuche bot Seiten an, die es nicht mehr gibt.** Einige Einträge der Schnellsuche, etwa Sicherheit und Sitzungen im Profil der Wache, führten auf eine fehlende Seite. Sie sind entfernt.
- **Betreute Mitglieder zeigten keine Profildaten.** Auf der Mitgliederseite eines Erziehungsberechtigten standen die betreuten Mitglieder mit leeren Profilfeldern da. Ihre Angaben erscheinen jetzt wie die der Erziehungsberechtigten.

## v26.22.6

Die Felder einer Anwesenheitsvorlage und einer Warteliste werden direkt in der Liste bearbeitet, so wie die Felder eines Termins. In der Mehrfach-Erstellung behalten Termine die eingegebene Uhrzeit und bieten nur die Felder der gewählten Anwesenheitsvorlage an.

### Verbesserungen

- **Felder einer Anwesenheitsvorlage werden direkt bearbeitet.** Die Felder einer Anwesenheitsvorlage werden in der Liste selbst geschrieben, wie die Felder eines Termins: Name, Typ, Einstellungen und Breite stehen in der Karte jedes Feldes, ein Feld wird in der Liste oder in der Vorschau an eine andere Stelle gezogen, und alle Felder werden mit einem Knopf gespeichert.
- **Felder einer Warteliste werden direkt bearbeitet.** Die Felder einer Warteliste werden auf dieselbe Weise in der Liste geschrieben und zusammen gespeichert, statt über einen Dialog je Feld.
- **Das Laden einer Termin-Vorlage steht zuerst.** In der Mehrfach-Erstellung steht die Wahl einer Termin-Vorlage ganz oben im ersten Schritt, über den Angaben, die sie ausfüllt.
- **Termine der Mehrfach-Erstellung zeigen ihre Uhrzeit.** Die Tabelle der zu erstellenden Termine zeigt neben jedem Datum die Start- und Endzeit.

### Fehlerbehebungen

- **Termine der Mehrfach-Erstellung standen zur falschen Uhrzeit.** Termine, die in der Mehrfach-Erstellung aus einem Zeitplan oder einer importierten Datei angelegt wurden, lagen um den Unterschied zwischen der Uhr des Lesers und UTC neben der eingegebenen Uhrzeit. Sie behalten jetzt die eingegebene Uhrzeit in der Zeitzone des Lesers, auch über eine Zeitumstellung hinweg.
- **Die Mehrfach-Erstellung bot die Felder jeder Anwesenheitsvorlage an.** „Aus der Anwesenheitsvorlage übernehmen“ listete in der Mehrfach-Erstellung die Felder aller Anwesenheitsvorlagen der Wache auf. Jetzt werden nur die der für die Termine gewählten Vorlage angeboten.

## v26.22.5

Formatierter Text in Blöcken von Seiten und News erscheint wieder formatiert statt als Rohtext. Termin-Highlights zeigen, wann der Termin endet, und halten lange Beschreibungen kurz.

### Verbesserungen

- **Termin-Highlights zeigen das Ende und eine kurze Beschreibung.** Der Block „Termin (Highlight)“ zeigt neben dem Beginn auch, wann der Termin endet. Die Beschreibung ist standardmäßig auf wenige Zeilen gekürzt, eine Einstellung des Blocks zeigt sie vollständig.

### Fehlerbehebungen

- **Manche Blöcke zeigten Formatierungszeichen als Text.** Beschreibungen in den Blöcken für Termin-Highlight, Terminrückblick, Zitat, Tabs, Blog-Abo, Formular, Quiz und Mitglied im Porträt sowie auf der Terminseite einer Partnerwache zeigten Sternchen und Rauten statt Formatierung. Sie erscheinen jetzt formatiert.

## v26.22.4

Der Tag, an dem ein Mitglied beigetreten ist, steht in der Mitgliederliste und auf der Seite des Mitglieds und lässt sich beim Import übernehmen. Mitglieder öffnen sich aus der Liste in einem neuen Tab. Das Menü bleibt auf älteren Tablets nicht mehr über der Seite stehen.

### Verbesserungen

- **Das Eintrittsdatum ist sichtbar und importierbar.** Der Tag, an dem ein Mitglied beigetreten ist, steht als Spalte der Mitgliederliste zur Auswahl, erscheint auf der Seite des Mitglieds und lässt sich beim Import aus einer Spalte übernehmen.
- **Mitgliederseiten öffnen sich aus der Liste in einem neuen Tab.** Die Knöpfe zum Ansehen und Bearbeiten in der Mitgliederliste sind Links, so dass sich ein Mitglied mit der mittleren Maustaste oder dem Kontextmenü in einem neuen Tab öffnet.
- **Bewegungen öffnen sich aus ihrer Liste in einem neuen Tab.** Der Knopf „Ablauf ansehen“ ist ein Link, so dass sich eine Bewegung auch in einem neuen Tab öffnet.

### Fehlerbehebungen

- **Das Menü blieb auf manchen Tablets offen.** In manchen älteren Tablet-Browsern verdeckte das Menü einen Teil der Seite und ließ sich weder schließen noch einklappen. Es gleitet dort jetzt wie auf anderen Geräten zur Seite.

## v26.22.3

Benachrichtigungen gelten als gelesen, sobald sie aus einer Mail, einem Feed oder der App geöffnet werden, und gelesene kommen nicht mehr in die nächste Mail. Ältere Benachrichtigungen lassen sich unter den ungelesenen wieder anzeigen. Die Startseite heißt auf Deutsch „Übersicht“.

### Verbesserungen

- **Der Brief-Editor zeigt die Schriftgröße des Briefs.** Kopf, Text und Fußzeile einer Briefvorlage zeigen ihren Text in der Größe, in der der Brief ihn druckt, und folgen der Seiteneinstellung, wenn sie sich ändert. Die Schriftgröße der Seite lässt sich mit einem Klick auf den Standard zurücksetzen.
- **Mediendateien lassen sich in Ordner ziehen.** In der Mediathek lässt sich eine Datei auf einen Ordner in der Seitenleiste, auf eine Ordnerkachel oder auf einen Schritt im Pfad darüber ziehen, um sie dorthin zu verschieben. Wird eine von mehreren ausgewählten Dateien gezogen, wandern alle mit.
- **Eingefügte Ember-Links zeigen ihren Titel.** Wird die Adresse einer Neuigkeit, eines Termins, eines Wiki-Artikels oder einer Seite der Wache oder einer Partnerwache in den Texteditor eingefügt, steht dort ein Link mit ihrem Titel oder dem Namen der Seite. Rückgängig holt die Adresse zurück, Links zu anderen Seiten bleiben wie eingefügt.
- **Zeilenhöhe und Zeichenabstand im Texteditor.** Ein neuer Button für Abstände setzt die Zeilenhöhe von Absätzen und den Abstand zwischen den Buchstaben markierter Wörter, jeweils in wenigen festen Stufen. Seiten, Artikel, Neuigkeiten und gedruckte Briefe zeigen beides genauso.
- **Bilder stehen links, mittig oder rechts.** Ein Bildblock, der schmaler als seine Spalte ist, etwa mit einer maximalen Höhe, lässt sich links, mittig oder rechts ausrichten, die Bildunterschrift steht auf derselben Seite. Seiten, Artikel, Neuigkeiten und gedruckte Briefe zeigen es dort.
- **Ältere Benachrichtigungen lassen sich wieder anzeigen.** Ein Knopf unter den ungelesenen Benachrichtigungen listet die schon gelesenen unter den 50 neuesten. Das geht auf der Übersicht und auf der Benachrichtigungsseite eines Verbands.

### Änderungen

- **Die Startseite heißt „Übersicht“.** Oberfläche und Hilfe nennen die Startseite auf Deutsch „Übersicht“ statt „Dashboard“.
- **Dokumente erstellen hat einen eigenen Menüpunkt.** Dokumente, die Mitglieder aus den Vorlagen der Wache selbst erstellen, stehen nicht mehr unter Meine Dokumente, sondern unter Dokumente → Selbst erstellen, wo sich ein erstelltes Dokument gleich öffnet. Meine Dokumente zeigt Erziehungsberechtigten einen Reiter je Person, für sich und jedes Kind, mit einem größeren Suchfeld über der Liste.
- **Speichern zeigt sich am Speichern-Knopf.** Dokumentvorlagen, die Nutzung einer Verbandsvorlage durch die Wache, Seiten, die Zusammensetzung einer Checkliste und Eintragungen pro Termindatum zeigen Speichern und Gespeichert am Knopf statt in einer eingeblendeten Meldung. Einstellungen, die sofort gespeichert werden, etwa die der Instanz und das öffentliche Wiki eines Verbands, zeigen denselben Stand daneben.
- **Termine zeigen zuerst ihre Zeit.** Die allgemeinen Angaben eines Termins zeigen Beginn und Ende über der Beschreibung, und die Anwesenheitsvorlage steht in einer eigenen Zeile.
- **Absätze stehen enger beieinander.** Neuigkeiten, Seiten, Artikel und die Hilfe lassen weniger Platz zwischen Zeilen und Absätzen, so dass ein neuer Absatz nicht mehr wie eine Leerzeile aussieht.
- **Schriftgrößen stehen in Punkt.** Der Texteditor setzt Wörter in einer Größe in Punkt von 5 bis 72, wie es Briefe schon tun. Texte mit Größen in Pixeln sehen weiter gleich aus und werden beim nächsten Speichern in Punkt abgelegt.

### Fehlerbehebungen

- **Dokumentvorschauen ließen sich nicht vergrößern oder verschieben.** Die Vorschau einer Vorlage, eines erstellten Dokuments und einer Sammelerstellung zeigte keine Zoom-Knöpfe, und ein vergrößertes Dokument ließ sich nicht mit der Maus verschieben. Jede Dokumentansicht lässt sich jetzt vergrößern und vergrößert verschieben.
- **Dokumente hatten in der Rechteauswahl kein Symbol.** Die Rechte für Dokumente waren die einzige Gruppe in der Rechteauswahl ohne Symbol. Sie zeigen jetzt das Dokumentsymbol.
- **Die Ablage zeigte keine Vorschauen.** Jedes Dokument in der Ablage zeigte nur ein Dateisymbol, obwohl eine Vorschau erstellt worden war. Die Ablage zeigt die Vorschauen wieder.
- **Dokumentkacheln waren unterschiedlich breit.** In der Ablage zog ein langer Titel seine Kachel in die Breite und ließ große Lücken zwischen den Kacheln. Die Kacheln füllen jetzt ihre Spalte, lange Titel brechen um.
- **Ein geöffnetes Dokument nannte niemanden, dem es gehört.** Unter Meine Dokumente stand bei einem geöffneten Dokument, es sei keinem Mitglied zugeordnet, obwohl es als Dokument einer Person gelistet war. Es nennt jetzt diese Person.
- **Die Standardschrift fehlte auf der Schriftenseite.** Die Schrift, in der Dokumente standardmäßig gedruckt werden, etwa Berlin Type, stand in jeder Schriftauswahl, aber nicht auf der Schriftenseite. Sie steht jetzt mit einem Beispiel an erster Stelle der verfügbaren Schriften.
- **Leerzeilen verschwanden aus Texten.** Absichtlich leer gelassene Zeilen in Neuigkeiten, Seiten, Artikeln und Briefen wurden beim Speichern entfernt. Sie bleiben jetzt erhalten und erscheinen auf der Seite und im gedruckten Brief als Leerzeilen.
- **Gelesene Benachrichtigungen wurden trotzdem gemailt.** Schon in der App Gelesenes stand trotzdem in der nächsten Benachrichtigungsmail, bei Erziehungsberechtigten auch im Namen eines Kindes. Gelesenes bleibt jetzt aus der Mail heraus, und die Benachrichtigung des Kindes bleibt für das Kind ungelesen.
- **Der Zurück-Knopf eines Termins führte zur falschen Liste.** Für die Terminverwaltung öffnete der Zurück-Knopf eines Termins immer die Terminübersicht, egal von wo der Termin geöffnet wurde. Er führt jetzt zur vorherigen Seite zurück, oder zu den anstehenden Terminen, wenn es keine gibt.
- **Aus einer Mail oder einem Feed geöffnet, blieb eine Benachrichtigung ungelesen.** Wer dem Link einer Benachrichtigung aus einer Mail oder einem Feedreader folgte, hatte sie danach nicht als gelesen markiert. Das Öffnen markiert sie jetzt als gelesen, auch wenn vorher noch eine Anmeldung nötig ist.

## v26.22.2

Die Benachrichtigungseinstellungen nennen jeden Mailanbieter, über den eine Mail an ein Mitglied gehen kann, jeweils mit seinen Datenschutzhinweisen. Die Mailanbieter der Instanz lassen sich für Mitglieder mit Namen und Datenschutzhinweisen versehen. Erziehungsberechtigte bekommen eine Benachrichtigungsmail für sich und die Kinder, um die sie sich kümmern.

### Verbesserungen

- **Jeder Mailanbieter steht in den Benachrichtigungseinstellungen.** Kann eine Mail über mehrere Anbieter rausgehen, listen die Benachrichtigungseinstellungen alle in der Reihenfolge, in der sie versucht werden, jeweils mit ihren Datenschutzhinweisen. Beim Einschalten der Mails werden alle als Empfänger der Adresse genannt.
- **Die Mailanbieter der Instanz haben einen Namen und Datenschutzhinweise.** Unter Einstellungen → E-Mail bekommt jeder Anbieter der Instanz einen Namen und eine Adresse für Datenschutzhinweise, die Mitglieder jeder Wache sehen, die über ihn verschickt.

### Fehlerbehebungen

- **Der Mailanbieter hieß „Unbekannt".** Bei einer Wache, die nur über die Anbieter der Instanz verschickt, nannten die Benachrichtigungseinstellungen den Anbieter „Unbekannt". Jetzt zeigen sie den für ihn vergebenen Namen oder, wenn keiner vergeben ist, die Art des Anbieters.
- **Erziehungsberechtigte bekamen dieselbe Benachrichtigung mehrfach.** Sie erhielten ihre eigene Benachrichtigungsmail und eine weitere für jedes Kind ohne E-Mail-Adresse, oft mit denselben Neuigkeiten. Jetzt kommt eine Mail, die jede Benachrichtigung einmal aufführt und bei Einträgen nur für ein Kind dessen Namen nennt.

## v26.22.1

Benachrichtigungsmails zeigen das Logo der Wache, schreiben Daten so, wie es die Sprache der Lesenden tut, und verlinken auf die richtige Einstellungsseite.

### Fehlerbehebungen

- **Der Einstellungslink in Benachrichtigungsmails führte ins Leere.** Der Link unten in einer Benachrichtigungsmail öffnete eine Seite, die es nicht gibt, und bei Verbänden zeigte er auf eine Seite der Wache. Jetzt öffnet er die Benachrichtigungseinstellungen der Wache oder des Verbands, von dem die Mail kommt.
- **Mails der Wache zeigten kein oder ein kaputtes Logo.** Das Logo der Wache oben in einer Benachrichtigungsmail wurde nie geladen, und Mails zu Bewerbungen und Wartelisten zeigten gar keins. Jetzt zeigen diese Mails das Logo der Wache, wenn sie eines hat.
- **Daten in Benachrichtigungsmails und Feeds waren schwer zu lesen.** Daten erschienen als 2026-10-17, auch auf Deutsch. Jetzt stehen sie als 17.10.2026 auf Deutsch und als Oct 17, 2026 auf Englisch da.

## v26.22.0

Wachen erstellen aus eigenen Vorlagen und denen ihres Verbands Dokumente für ihre Mitglieder: Briefe aus Bausteinen wie die Seiten der Wache, mit Platzhaltern und mit Bausteinen, die nur manche Mitglieder bekommen, und ausgefüllte PDF-Formulare, etwa eine hochgeladene Einverständniserklärung. Ein Termin kann seine Teilnehmenden bitten, ein solches Formular mitzubringen oder einen Scan des unterschriebenen Exemplars einzureichen. Briefe und Formulare lassen für jede Person, die unterschreibt, ein leeres Unterschriftsfeld, und jede Vorlage nennt das Mitglied, das ihre Dokumente ausstellt und sie mit seiner gespeicherten Unterschrift automatisch unterschreiben lassen kann. Fordert die Verwaltung die Unterschriften an, werden Mitglieder und Erziehungsberechtigte per E-Mail darum gebeten und unterschreiben online aus ihren offenen Aufgaben, mit einer dort gezeichneten oder im Konto gespeicherten Unterschrift, und die Wache versiegelt jede unterschriebene Fassung, schickt allen, die unterschrieben haben, eine Kopie und lässt sie auf der Prüfseite nachprüfen. Dokumente nennen Personen mit ihrem amtlichen Namen und Erziehungsberechtigte in ihrer festgelegten Reihenfolge, und Pronomen folgen dem neuen Profilfeld für das Geschlecht oder verwenden den Vornamen. Die Verwaltung erstellt Dokumente auf der Seite eines Mitglieds, in der Ablage oder für viele Mitglieder auf einmal, und Mitglieder und Erziehungsberechtigte erstellen freigegebene Dokumente selbst im neuen Menü Dokumente. Vorlagen übernehmen ihren Text aus einem Word- oder OpenDocument-Dokument, drucken in mitgelieferten Schriften oder in Schriften, die die Instanz, ein Verband oder die Wache hochgeladen hat, und lassen sich als Ausgangspunkt für neue duplizieren. Wachen können ihre Mails über die Anbieter der Instanz verschicken, innerhalb eines Anteils jedes Anbieters, den die Instanz dafür freigibt. Hinter jedem Mitgliedsnamen liegt ein Kurzprofil, einen neuen eigenen Namen bestätigt zuerst die Mitgliederverwaltung, und private Tags sieht nur sie. Bevor ein bestehendes Konto zu einem Mitglied einer Wache kommt, fragt die Wache die Person, der es gehört, und Adresse und Anmeldung eines Kontos, das mehreren Wachen gehört, ändert nur sie selbst.

### Neue Funktionen

- **Briefvorlagen für Mitgliederdokumente.** Ein Brief entsteht aus Bausteinen wie die Seiten der Wache, mit Kopfzeile, Text und Fußzeile in Zeilen mit bis zu drei Spalten (vier in Kopf- und Fußzeile), mit waagrechten Trennlinien, senkrechten zwischen zwei Spalten und Abständen und mit Platzhaltern für Mitgliederdaten, Erziehungsberechtigte und die Wache, deren Datumsangaben in einem fertigen oder eigenen Format erscheinen. Ein Baustein lässt sich auf Gruppen, Mitgliedsarten oder Tags beschränken oder auf Mitglieder mit oder ohne zweite erziehungsberechtigte Person, und Pronomen folgen dem Geschlechtsfeld in der Sprache des Briefs.
- **Geschlecht als Art von Profilfeld.** Ein Geschlechtsfeld ist eine Auswahl, deren Antworten die Pronomen tragen, mit denen Dokumente in jeder Sprache über das Mitglied schreiben, oder stattdessen den Vornamen. Eine Wache hat eines, das eigene oder das des Verbands, und ein bestehendes Auswahlfeld lässt sich zu einem umstellen, wobei alle Antworten bleiben.
- **PDF-Vorlagen füllen hochgeladene Formulare.** Auf die Seiten eines hochgeladenen PDFs wie einer Einverständniserklärung kommen Textfelder, Kreuze und Unterschriftsfelder, und eigene Formularfelder des PDFs, auf der Seite umrandet, werden mit Mitgliederdaten gefüllt. Eine neue Fassung des PDFs behält die Felder, und schon erstellte Dokumente behalten die Fassung, aus der sie stammen.
- **Leere Unterschriftsfelder für jede Person, die unterschreibt.** Briefe setzen Unterschriftszeilen mit einem kurzen Text darunter, PDF-Vorlagen Unterschriftsfelder, für die teilnehmende Person, die ausstellende Person, die erste oder zweite erziehungsberechtigte Person, alle Erziehungsberechtigten mit je einem eigenen Feld oder eine beliebige von ihnen. Gedruckt erscheinen die Felder als Linien zum Unterschreiben mit dem Namen der unterschreibenden Person darunter, oder ihrer Rolle, wo niemand bekannt ist, in der Datei bleiben sie leer für eine spätere Unterschrift, und bei nur einer erziehungsberechtigten Person entfallen Zeile und Angaben der zweiten.
- **Dokumente werden online unterschrieben.** Mitglieder und Erziehungsberechtigte unterschreiben aus ihren offenen Aufgaben alle Felder, die auf sie warten, in einem Durchgang, über mehrere Dokumente und für jedes Kind: Sie lesen jedes Dokument, haken jede Erklärung ab und bestätigen danach einmal mit Passkey, Sicherheitsschlüssel, Code aus der Authenticator-App oder, ohne zweiten Faktor, mit dem Passwort. Ein unterschriebenes Feld zeigt das Unterschriftsbild, jede Unterschrift legt eine neue, von der Wache versiegelte und unter `/verify` prüfbare Fassung ab, und der Nachweis, wer wann wie unterschrieben hat, lässt sich daneben herunterladen, für sich oder mit dem Dokument zu einer Kopie zum Weitergeben verbunden.
- **Eine eigene Unterschrift.** Unter Konto → Unterschrift wird eine Unterschrift gezeichnet, als Name in Schreibschrift getippt oder als Foto oder Scan hochgeladen, aus dem sie mit durchsichtigem Hintergrund ausgeschnitten wird. Sie gilt an jeder Wache und wird beim Unterschreiben verwendet; ohne sie wird beim Unterschreiben eine gezeichnet, und ein Kind, das über das Konto einer erziehungsberechtigten Person unterschreibt, zeichnet immer seine eigene.
- **Briefe mit der Unterschrift der ausstellenden Person.** Nennt eine Vorlage ihre ausstellende Person und hat diese unter Konto → Unterschrift zugestimmt, trägt jeder daraus erstellte Brief, auch ein Dokument zum Mitbringen für einen Termin, ihr Unterschriftsbild im Feld der ausstellenden Person und wird von der Wache versiegelt. Ohne diese Zustimmung oder ohne gespeicherte Unterschrift bleibt das Feld leer, und der Brief wird nicht versiegelt.
- **Unterschriften werden erbeten, angemahnt und als Kopie verschickt.** Wer ein Dokument unterschreiben soll, erfährt es in der App und per E-Mail und wird wöchentlich bis zu dreimal erinnert, solange die Unterschrift fehlt, und wer darum gebeten hat, erfährt von jeder Unterschrift. Danach bekommt jede Person, die unterschrieben hat, eine E-Mail mit dem SHA-256 der versiegelten Fassung und Links auf sie und ihren Nachweis, das PDF selbst nur dort, wo seine Vorlage es erlaubt.
- **Vorlagen legen fest, was Unterschreibende erklären.** Jede Unterschriftszeile und jedes Unterschriftsfeld einer Vorlage kann die Erklärung tragen, die beim Unterschreiben bestätigt wird; sonst gilt eine übliche Erklärung in der Sprache der Vorlage, in der Erziehungsberechtigte mit Namen des Mitglieds erklären, dass sie erziehungsberechtigt sind. Die Verwaltung fordert die Unterschriften gleich nach dem Erstellen eines Dokuments an oder später unter Dokumente → Erstellte Dokumente, und die Vorlage legt fest, wie viele Monate unterschriebene Dokumente nach dem Austritt aufbewahrt werden und ob die Kopie per E-Mail das PDF enthält.
- **Die Verwaltung behält Unterschriften im Blick.** Die Kachel eines Dokuments und Dokumente → Erstellte Dokumente zeigen, ob es unterschrieben, teilweise unterschrieben, offen, zurückgezogen oder ersetzt ist, markieren ein Feld, das niemand unterschreiben kann, und bieten die aktuelle versiegelte Fassung und jede frühere zum Herunterladen an. Die Verwaltung sieht jedes Feld mit der Person, die unterschreiben soll, und wie bestätigt wurde, hält eine Unterschrift auf Papier fest, erlässt ein Feld oder zieht es oder die ganze Anfrage zurück und bittet für ein berichtigtes Dokument neu um Unterschriften.
- **Felder zum Ausfüllen beim Unterschreiben.** Brief- und PDF-Vorlagen können Unterschreibende um eigene Angaben bitten, etwa eine Telefonnummer für den Notfall, jeweils mit Bezeichnung, als Pflichtangabe oder freiwillig und mit einer Höchstzahl an Zeichen. Die Angaben werden beim Unterschreiben eingetragen, vor dem Versiegeln in das Dokument geschrieben und im Signaturnachweis aufgeführt.
- **Zeitstempeldienste für Siegel.** Jedes Siegel trägt einen Zeitstempel vom ersten öffentlichen Zeitstempeldienst aus `signing.timestampUrls`, der antwortet und nur einen Hashwert des Dokuments erhält, und `signing.timestamps` schaltet sie ab. Ein Dienst außerhalb der mitgelieferten Liste braucht das Stammzertifikat, unter dem er antwortet, in `signing.timestampRoots`, sonst wird er nie gefragt.
- **Zeitstempel unterschriebener Dokumente werden erneuert.** Mit `signing.archiveTimestamps`, normal aus, bekommt ein unterschriebenes Dokument, dessen neuester Zeitstempel bald abläuft, einen neuen über das ganze Dokument als neue Fassung, so dass seine Siegel belegbar bleiben, solange es aufbewahrt wird. Ein unterschriebenes Dokument, das versiegelt wurde, während kein Zeitstempeldienst antwortete, bekommt seinen Zeitstempel als neue Fassung, sobald wieder einer antwortet.
- **Siegel-Schlüssel nach verlorener Schlüsseldatei.** Geht `data/secrets/encryption.key` verloren, listet die Administration die Siegel-Schlüssel, die sich nicht mehr öffnen lassen, und keine Wache versiegelt mehr, bis ein Administrator sie unter Einstellungen → Sicherheit → Siegel-Schlüssel aufgibt; von selbst geschieht das nie. Beim nächsten Versiegeln entstehen neue Schlüssel, und schon versiegelte Dokumente bleiben über das weiter veröffentlichte Zertifikat der alten Zertifizierungsstelle gültig.
- **Jede Vorlage nennt ihre ausstellende Person.** Eine Vorlage nennt ein Mitglied der Wache und seine Funktion, die in jedem Dokument die Platzhalter der ausstellenden Person mit dem amtlichen Namen füllen, auch beim Selbst-Erstellen, und die Unterschriftszeile der ausstellenden Person gehört diesem Mitglied. Die Verwaltung wählt für ein Dokument oder eine Erstellung für viele ein anderes Mitglied, und ohne aktuelles Mitglied als ausstellende Person nennt die Vorlage diese als fehlende Angabe.
- **Dokumente für ein Mitglied erstellen.** Auf der Seite eines Mitglieds oder in der Ablage, wo das Mitglied gewählt wird, entsteht aus einer Vorlage ein Dokument, nach einer Vorschau, die fehlende Angaben nennt, und es liegt bei den Dokumenten des Mitglieds. Briefe liegen als PDF/A vor, und jedes Dokument ist mit der Fassung der Vorlage und dem SHA-256 der Datei vermerkt, was Dokumente → Erstellte Dokumente auflistet.
- **Mitglieder erstellen Dokumente selbst.** Freigegebene Vorlagen erscheinen unter Dokumente → Meine Dokumente, für sich selbst und für jedes Kind. Erstellt wird, sobald das Profil die nötigen Angaben enthält, und dasselbe Dokument erst wieder nach einer Wartezeit, normal 30 Tage.
- **Dokumente für viele Mitglieder auf einmal.** In der Ablage oder für Mitglieder, die in der Mitgliederliste ausgewählt sind, entsteht aus einer Vorlage im Hintergrund ein Dokument für jedes Mitglied, nach einer Vorschau, die die fehlenden Angaben jedes Mitglieds nennt. Die Erstellung läuft weiter, wenn die Seite geschlossen wird, und nennt die Mitglieder, für die nichts abgelegt werden konnte, mit dem Grund.
- **Dokumente zum Mitbringen zu Terminen.** Ein Termin oder eine Termin-Vorlage verlangt von den Teilnehmenden Dokumente aus Vorlagen für Termine, die Name, Zeiten und Ort des Termins ausfüllen; ohne Anmeldung zählt als teilnehmend, wem der Termin gilt. Auf der Terminseite unterschreiben Teilnehmende oder ihre Erziehungsberechtigten jedes Dokument online, laden es ausgefüllt herunter oder als Scan hoch, und wer die Anmeldungen verwaltet, sieht je Dokument alle Teilnehmenden in drei Gruppen, zu erledigen, fehlt noch und erledigt, mit Exemplar, versiegelter Fassung und Scan zum Herunterladen.
- **Unterschriebene Scans von Dokumenten zum Mitbringen.** Auf der Terminseite reichen Teilnehmende und ihre Erziehungsberechtigten einen Scan des unterschriebenen Exemplars ein, ohne das Recht zum Hochladen von Dokumenten zu brauchen, und der Scan liegt bei den Dokumenten der teilnehmenden Person. Solange er darauf wartet, dass die Anmeldeverwaltung ihn als auf Papier unterschrieben bestätigt oder ablehnt, wird niemand gebeten oder erinnert, dieses Exemplar online zu unterschreiben; eine Ablehnung fragt die Unterschriften erneut an und nennt der Person und ihren Erziehungsberechtigten den Grund.
- **Dokumente zum Mitbringen werden bei der Anmeldung unterschrieben.** Hat ein Dokument zum Mitbringen Unterschriftsfelder, legt die Anmeldung das Exemplar der teilnehmenden Person ab, bittet um die Unterschriften und endet mit der Wahl, online zu unterschreiben, das Exemplar zum Lesen oder Ausdrucken herunterzuladen, einen Scan einzureichen oder es später zu erledigen; ein später ergänztes Dokument bittet auch alle bereits Angemeldeten darum, und ein entferntes zieht die offenen Unterschriften zurück. Die Terminseite zeigt jede Unterschrift als unterschrieben, offen, auf Papier bestätigt oder erlassen, und Teilnehmenden und Erziehungsberechtigten die der ausstellenden Person als eine, die die Wache gibt, statt als fehlend; ein bestätigter Scan erledigt die offenen, und eine Abmeldung zieht sie zurück.
- **Mitglieder von Partnerwachen unterschreiben bei sich.** Ein geteilter Termin gibt jedes Dokument zum Mitbringen mit Unterschriftsfeldern als ein Exemplar je Termintag an seine Partnerwachen, das nur den Termin und die Wache nennt, und deren Mitglieder unterschreiben es an ihrer eigenen Wache: bei der Anmeldung, auf der Terminseite, wenn der Termin keine Anmeldung braucht, oder wenn ein Dokument nach ihrer Anmeldung hinzukommt. Jedes versiegelte Exemplar, auch ein Widerruf, geht an die Wache des Termins zurück, die das Siegel der Partnerwache prüft, es aufbewahrt und die Unterschreibenden auflistet; kann eine Partnerwache nicht unterschreiben, fehlt die Unterschrift ihrer Mitglieder, und stattdessen lässt sich ein unterschriebenes Papierexemplar bestätigen.
- **Vereinbarungen bei Terminen ohne Anmeldung.** Bei einem Termin ohne Anmeldung wird ein Dokument zum Mitbringen mit Unterschriftsfeldern auf der Terminseite online unterschrieben, und die Unterschrift gilt als Zusage, eine Absage für diesen Tag wird damit zurückgenommen. Wer die Anmeldungen verwaltet, sieht im Tab Anwesenheit, wer unterschrieben und wer danach doch abgesagt hat.
- **Unterschriebene Vereinbarungen lassen sich widerrufen.** Die Person selbst, eine erziehungsberechtigte Person oder wer unterschrieben hat, widerruft eine online unterschriebene oder auf Papier bestätigte Vereinbarung auf der Terminseite oder beim Dokument, wahlweise mit Grund, und wer den Termin betreut oder um die Unterschriften gebeten hat, wird benachrichtigt. Die unterschriebene Fassung bleibt als Nachweis, bei einer Online-Unterschrift hält eine neue versiegelte Fassung den Widerruf fest, und bei einem Termin mit Anmeldung wird die Anmeldung markiert und die Vereinbarung erneut angefragt; ein Scan, der noch auf Bestätigung wartet, wird stattdessen zurückgezogen.
- **Verbände führen Vorlagen für ihre Wachen.** Ein Verband schreibt Brief- und PDF-Vorlagen in seiner Verwaltung, und seine Wachen verwenden sie neben ihren eigenen, ohne sie zu ändern. Jede Wache entscheidet, ob und welche ihrer Mitglieder eine davon selbst erstellen und wer von ihnen sie ausstellt, und Platzhalter füllen sich aus der eigenen Wache des Mitglieds und dem Verband.
- **Word- und OpenDocument-Texte füllen eine Vorlage.** Eine .docx- oder .odt-Datei füllt den Text einer Briefvorlage als Textbaustein, und ein Bild auf eigener Zeile wird zum Bildbaustein. Lücken in eckigen Klammern für einen Namen oder ein Geburtsdatum werden zu Platzhaltern, wo ihre Wörter bekannt sind.
- **Vorlagen werden an ihrer ersten Seite erkannt.** Die Liste der Vorlagen und jede Auswahl einer Vorlage zeigen Kacheln mit einem Bild der ersten Seite und Abzeichen für die Art und jede eingeschaltete Einstellung, und Suche, Filter und Sortierung gelten für alle Vorlagen. Eine Vorlage, auch eine des Verbands, wird aus der Liste oder ihrem Editor zu einer neuen Vorlage der Wache dupliziert, mit allem, was sie enthält, und einer eigenen Kopie ihres PDFs.
- **Schriften für Dokumente.** Liberation Sans, Serif und Mono bringt jede Installation mit, Briefe drucken außerdem in Libertinus Serif, New Computer Modern und DejaVu Sans Mono, und die Instanz, ein Verband und eine Wache laden eigene Schriften hoch, eine TrueType- oder OpenType-Datei pro Schnitt, deren Lizenz das Einbetten erlaubt, auf Wunsch mit einer Webfassung für den Vorlageneditor. Jede Schriftauswahl zeigt jede Schrift mit ihrer Herkunft und einer Zeile Beispieltext, der Vorlageneditor zeigt den Text eines Briefs und einzelne Wörter in den Schriften, in denen sie gedruckt werden, und die eigene Schrift einer Wache ersetzt eine gleichnamige von weiter oben.
- **Ein Kurzprofil hinter jedem Namen.** Wer mit der Maus auf dem Namen oder Bild eines Mitglieds verweilt oder am Handy auf das Bild tippt, sieht eine kleine Karte mit Bild, Erziehungsberechtigten, verwalteten Mitgliedern, Tags und Gruppen. Erwähnungen in Kommentaren öffnen dieselbe Karte.
- **Ein neuer Name wartet auf Bestätigung.** Ändern Mitglieder ihren eigenen Namen, gilt er erst, wenn jemand mit dem Recht, Mitgliederänderungen zu bestätigen, ihn unter Mitglieder → Änderungen freigibt. Eine Ablehnung kann eine Begründung haben, die das Mitglied in der Benachrichtigung sieht.
- **Tags, die nur die Mitgliederverwaltung sieht.** Ein Tag kann privat sein: Nur wer Mitglieder einsehen darf, sieht es, das markierte Mitglied selbst nicht. Ein privates Tag kennzeichnet Mitglieder, legt aber keine Zielgruppe, keine Einschränkung und keinen Zugriff fest.
- **Anfragen, ein bestehendes Konto zu verknüpfen.** Nimmt eine Wache ein Mitglied oder ein Verband eine Person auf, zu deren E-Mail-Adresse es schon ein Konto gibt, wird die Person nach der Anmeldung und, wo die Installation Mails versendet, per Mail gefragt und antwortet unter Konto → Verknüpfungen. Die Seite des Mitglieds und das Verbandsteam zeigen, ob eine Anfrage wartet, abgelehnt wurde oder nach 30 Tagen abgelaufen ist, und eine wartende oder abgelaufene Anfrage geht einen Tag später erneut hinaus.
- **Wachen verschicken über die Mailanbieter der Instanz.** Die Verwaltung der Instanz gibt einer Wache die Anbieter der Instanz frei, auf der Seite der Wache in der Administration oder für viele Wachen auf einmal in der E-Mail-Konfiguration, auf Wunsch mit einem Tageslimit je Wache. Die Mails der Wache gehen dann über die Instanz, sobald ihre eigenen Anbieter für den Tag ausgeschöpft sind oder wenn sie keine hat, von der Adresse der Instanz und mit dem Namen der Wache.
- **Ein Anteil jedes Anbieters der Instanz für die Wachen.** Alle freigegebenen Wachen zusammen nutzen höchstens einen festen Prozentsatz vom Tageslimit jedes Anbieters der Instanz, normal 50, damit der Rest für die Mails der Instanz frei bleibt. Er wird in der E-Mail-Konfiguration oder mit `mailing.stationShare` (`MAILING_STATIONSHARE`) eingestellt, und das Mailprotokoll zeigt den Anteil jedes Anbieters, welche Wachen ihn heute genutzt haben, und eine Warnung bei einem Anbieter ohne Tageslimit.
- **Wachen sehen, was die Instanz für sie verschickt.** Unter Wache → E-Mail-Versand steht, ob die Instanz die Mails der Wache mitverschickt und wie viele heute so rausgingen. Die Zustellung führt die Anbieter der Instanz nach den eigenen auf.

### Verbesserungen

- **Erziehungsberechtigte haben eine Reihenfolge.** Auf der Seite eines Mitglieds lassen sich seine Erziehungsberechtigten mit den Pfeilen oder per Ziehen ordnen. Dokumente nennen die erste Person als Erziehungsberechtigte 1 und die zweite als Erziehungsberechtigte 2.
- **Importe lesen Dateien als das, was sie sind.** Der Import ins Wiki und der Import rechtlicher Dokumente erkennen Word-, OpenDocument- und EPUB-Dateien an ihrem Inhalt, auch unter einem anderen Dateinamen.
- **Profilfelder des Verbands in Vorlagen.** Vorlagen nennen die Antworten auf die Profilfelder des Verbands sowie Name und Anschrift des Verbands. Vorlagen einer Wache bieten die Felder des Verbands an, die die Wache erreichen.
- **Medien für Verbände.** Die Verwaltung eines Verbands hat eine Medienseite für die Bilder seiner Vorlagen, seines Wikis und seiner Neuigkeiten. Bilder, die eine Vorlage verwendet, bleiben beim Aufräumen ungenutzter Dateien erhalten.
- **Wer Vorlagen schreibt, sieht alle Medien.** Wer Dokumentvorlagen schreibt, sieht und ordnet alle Dateien in den Medien der Wache, nicht nur die eigenen Uploads.
- **Textausrichtung im Texteditor.** Absätze und Überschriften in Seiten, Neuigkeiten, Wiki-Artikeln und Briefen lassen sich über die Werkzeugleiste des Editors linksbündig, zentriert, rechtsbündig oder im Blocksatz ausrichten. Die Ausrichtung erscheint auf den veröffentlichten Seiten und in den PDFs von Briefen und Wiki.
- **Jede Farbe für Text und Hervorhebung.** Neben den fertigen Farben nehmen Textfarbe und Hervorhebung im Editor jede Farbe als Hex-Code oder aus einem Farbwähler an. Die gewählte Farbe erscheint auf den veröffentlichten Seiten und in den PDFs von Briefen und Wiki.
- **Eine Schriftgröße für markierte Wörter.** Über die Werkzeugleiste des Editors bekommen markierte Wörter in Seiten, Neuigkeiten, Wiki-Artikeln und Briefen eine Größe von 6 bis 96 Pixeln, und ein leeres Feld gibt ihnen die normale Größe zurück. Die Größe erscheint auf den veröffentlichten Seiten und in den PDFs von Briefen und Wiki.
- **Ausrüstung von anderen Installationen steht in der Liste.** Ausrüstung, die eine Partnerwache auf einer anderen Installation verleiht, steht jetzt nach der Übergabe bei der ausgeliehenen Ausrüstung und verschwindet bei der Rückgabe wieder. Beide Installationen brauchen dafür diese Version.
- **Partner leihen weiter bei einer umgezogenen Wache.** Zieht eine Wache auf eine andere Installation um, erreichen die Wachen, die sie zurücklässt, sie dort als Partner auf einer anderen Installation. Ihre Leihanfragen und ihre verliehene und ausgeliehene Ausrüstung bleiben bei ihnen und gehen wie gewohnt zurück.
- **Eine Antwortadresse für die Mails der Wache.** Unter Wache → E-Mail-Versand nennt eine Wache die Adresse, an die Antworten auf ihre Mails gehen. Sie gilt für jede Mail der Wache, egal über welchen Anbieter sie geht.
- **Mails der Wache warten auf den nächsten Tag.** Haben alle Anbieter einer Wache ihr Tageslimit erreicht, gehen weitere Mails der Wache am nächsten Tag raus, statt verworfen zu werden.

### Sicherheit

- **Anmelden für Termine von Partnerwachen nur für sich selbst.** Ein Mitglied konnte ein anderes Mitglied seiner Wache bei einem Termin einer Partnerwache anmelden, abmelden oder wieder anmelden. Das können jetzt nur das Mitglied selbst, seine Erziehungsberechtigten und wer die Termine der Wache betreut.
- **Tags bleiben in ihrer Wache.** Wer Tags verwaltet, konnte Mitglieder anderer Wachen einem Tag zuordnen und dann ihre Namen und Adressen lesen. Ein Tag hält jetzt nur noch Mitglieder seiner eigenen Wache.
- **Ein Import bleibt bei der importierten Wache.** In manchen Fällen konnte ein Import einer Wache von einer anderen Installation Leihanfragen und Nachrichten an andere Wachen dieser Installation hängen oder ein Mitglied allein über den Namen mit dem Konto einer anderen Person verbinden. Ein Import erreicht jetzt nur die importierte Wache und ihre Partner.
- **Importierte Passwörter gelten nur für neue Konten.** Ein Import einer Wache konnte einem Konto dieser Installation ohne Passwort eines setzen, wenn er dessen E-Mail-Adresse nannte. Passwörter aus einem Import erhalten jetzt nur die Konten, die dieser Import anlegt.
- **Bestehende Konten kommen nur mit Zustimmung zu einer Wache.** Eine Einladung oder ein Import mit der E-Mail-Adresse eines bestehenden Kontos hängte dieses Konto an die Wache, ohne die Person zu fragen, der es gehört. Das Mitglied bleibt jetzt ohne Konto, bis die Person der Anfrage zustimmt.
- **Geteilte Konten behalten Adresse und Anmeldung.** Eine Wache oder eine erziehungsberechtigte Person konnte E-Mail-Adresse, Anmeldenamen, Passwort, zweiten Faktor oder Passkeys eines Kontos ändern, das auch zu einer anderen Wache oder einem Verband gehört. Das ändert jetzt nur die Person selbst, und ein Konto, das ein Import einer Wache angelegt hat, bleibt genauso geschützt, bis die Person es über den zugeschickten Link einrichtet oder, wenn keine E-Mail sie oder eine erziehungsberechtigte Person erreicht, sich anmeldet und das importierte Passwort ersetzt.

### Änderungen

- **Dokumente haben ein eigenes Menü.** In der Seitenleiste gibt es die Gruppe Dokumente mit Meine Dokumente, der Ablage, den Vorlagen, den erstellten Dokumenten und den Schriftarten, wobei Ablage, Vorlagen und Schriftarten bisher unter Mitglieder lagen. Alte Adressen und die Links in früheren Benachrichtigungen führen auf die neuen Seiten.
- **Wachadministration verwaltet Dokumentvorlagen.** Das Recht der Wachadministration umfasst jetzt das neue Recht für Dokumentvorlagen, das auch Teil des Rechts für Dokumente ist.
- **Verbandsadministration verwaltet Vorlagen und Schriften.** Das Recht der Verbandsadministration umfasst das neue Verbandsrecht für Dokumentvorlagen und Schriften, das auch die Medien des Verbands öffnet.
- **Ein Name für Mitglieder auf Probe.** Die Oberfläche nannte sie je nach Seite "Probe" oder "Schnupperer". Jetzt heißen sie überall "Probe", auch in der Einladung von der Warteliste und ihrer E-Mail.

### Fehlerbehebungen

- **Eine beendete Anmeldung konnte den Browser festhalten.** In manchen Fällen zeigte ein Browser nach dem Ende der Anmeldung nur noch Seiten mit „Melde dich zuerst an“, und die Anmeldeseite schickte ihn sofort zurück. Jetzt landet er wieder auf der Anmeldeseite.
- **Escape schloss den Textdialog nicht.** Im Textdialog der Editoren für Seiten, Neuigkeiten, Wiki und Vorlagen tat die Escape-Taste nichts, solange der Cursor im Text stand. Jetzt schließt sie den Dialog auch von dort.
- **Fenster im Editor wurden am Rand des Feldes abgeschnitten.** In manchen Fällen wurden die Farbauswahl, die Fenster für Links, Bilder und Videos im Texteditor und die Menüs von Zeilen und Bausteinen im Editor für Seiten vom Rand des Textfelds oder eines Dialogs abgeschnitten. Jetzt öffnen sie sich immer vollständig.
- **Mehrere Leerzeichen wurden zu einem.** Mehrere hintereinander getippte Leerzeichen im Texteditor schrumpften nach dem Speichern zu einem einzigen, auf Seiten, in Briefen und in Wiki-PDFs. Jetzt bleiben sie wie getippt, im Editor, auf der Seite und im Druck.
- **Text neben einem Bild begann tiefer.** In einer Zeile von Bausteinen auf Seiten und im Editor für Seiten begann Text neben einem Bild etwas unterhalb der Oberkante des Bildes. Jetzt beginnt er auf gleicher Höhe.
- **Die Mitgliederliste in Sichtbarkeitsfiltern war abgeschnitten.** Wo eine Einschränkung von Sichtbarkeit oder Zugriff eine Auswahl von Mitgliedern anbietet, öffnete sich die Liste nur so breit wie ihr Knopf, sodass Suche und Namen nicht zu lesen waren. Jetzt öffnet sie sich breit genug für die Namen und bleibt im Fenster.
- **Vorschaubilder von PDFs waren verpixelt.** Die kleinen Bilder von PDFs in der Mediathek, bei Dokumenten von Mitgliedern und bei Anhängen von Terminen waren so grob, dass ihr Text nicht zu lesen war. Jetzt werden sie feiner gezeichnet und in der Größe ihrer Kachel gezeigt.
- **Neue Tags verloren Farbe und Badge.** Ein Tag, das mit Farbe oder als Badge angelegt wurde, wurde ohne beides gespeichert, bis es bearbeitet wurde. Jetzt bleibt beides von Anfang an erhalten.
- **Beim Umzug einer Wache gingen Dateien und Einstellungen verloren.** Nach dem Umzug einer Wache auf eine andere Installation zeigten ihre Dateien mitunter den Inhalt eines anderen Eintrags oder gar keinen, und manchmal schlug der Umzug fehl. Auch Gruppenberechtigungen, der Zugriff auf Ordner im Wiki, Einschränkungen und Vorgaben nach Mitgliedstyp, gespeicherte Filter, Antworten auf Anmeldefragen, Inventar des Verbands, verliehene und ausgeliehene Ausrüstung samt ihren Leihanfragen, Ergebnisse von Inventarprüfungen, für Termine eingeplante Ausrüstung und Teile des Verlaufs der Profiländerungen konnten fehlen; jetzt kommt alles mit der Wache an, und Dokumente behalten Vorschaubild, Tags und Mitglieder.
- **Umgezogene Wachen auf eigenem Speicher zeigten falsche Dateien.** Lagen die Dateien einer Wache auf ihrem eigenen S3-, SMB- oder SFTP-Speicher, zeigten sie nach dem Umzug auf eine andere Installation mitunter den Inhalt eines anderen Eintrags oder gar keinen. Jetzt wird jede Datei innerhalb dieses Speichers dorthin kopiert, wo die umgezogene Wache sie sucht, und die regelmäßige Speicherprüfung löscht dort keine Dateien mehr, die eine der beiden Installationen noch nutzt.
- **Ein fehlgeschlagener Import löschte die Wache, in die er lief.** Schlug der Import von Daten einer anderen Wache in eine bestehende Wache fehl, wurde die bestehende Wache mit allem gelöscht, was sie enthielt. Jetzt bleibt die Wache mit allem bestehen, was sie enthielt.
- **Ein Import in eine Wache änderte ihre Identität.** Wurden die Daten einer anderen Wache in eine bestehende Wache importiert, übernahm diese die Identität der anderen und verlor damit den Zugang zu ihren eigenen Dateien und Partnern. Jetzt behält sie ihre eigene Identität.
- **Beim Umzug einer Wache fehlten Einträge oder kamen doppelt an.** In manchen Fällen ließ der Umzug einer Wache mit vielen Einträgen einige davon aus und brachte andere zweimal. Jetzt kommt jeder Eintrag genau einmal an.
- **Das Löschen eines Mitglieds konnte ein noch genutztes Konto löschen.** Wurde ein Mitglied gelöscht, das zu keiner anderen Wache gehörte, konnte auch sein Konto gelöscht werden, obwohl es noch eine Rolle in einem Verband hatte. Jetzt wird nur das Mitglied entfernt, und das Konto behält seine Rolle im Verband.
- **Die Ausrüstung eines Termins scheiterte ohne Zugriff aufs Inventar.** Mitglieder, die Termine bearbeiten, aber das Inventar nicht lesen dürfen, sahen beim Öffnen der Ausrüstung eines Termins einen Fehler und fanden beim Hinzufügen einer Zeile nichts zur Auswahl. Inventare, Arten und Gegenstände stehen jetzt allen zur Auswahl, die den Termin bearbeiten dürfen.
- **Eine zurückgenommene Absage zählte weiter als Absage.** Bei Terminen ohne Anmeldung konnte ein Mitglied, das seine Absage zurückgenommen hatte, weiter auf der Anwesenheitsliste als abwesend stehen, keine Erinnerung bekommen, im Kalender fehlen und bei den Absagen mitgezählt werden. Jetzt zählt es nach der Rücknahme wieder als erwartet, auch bei Absagen, die vor diesem Release zurückgenommen wurden.
- **System-Mails blieben manchmal für immer liegen.** Hatten alle Anbieter der Instanz ihr Tageslimit erreicht, wurde eine wartende Mail wie ein Passwort-Link in manchen Fällen nie verschickt, auch am nächsten Tag nicht. Jetzt geht sie am nächsten Tag raus.

## v26.21.5

Die Umfrageliste zeigt für jede Person, für die eine Umfrage ausgefüllt werden kann, ob schon eine Antwort vorliegt.

### Fehlerbehebungen

- **Erziehungsberechtigte sahen nicht, für wen eine Umfrage schon ausgefüllt war.** Die Umfrageliste zeigte pro Umfrage nur einen Button, der sich allein nach der eigenen Antwort richtete, sodass eine Antwort für ein verwaltetes Mitglied nicht zu sehen war. Jede Umfrage hat jetzt eine Zeile pro Person, für die sie ausgefüllt werden kann, mit dem Stand der Antwort und einem Button zum Ausfüllen oder Ändern.

## v26.21.4

E-Mail-Adressen werden bei der Anmeldung und beim Zurücksetzen des Passworts unabhängig von Groß- und Kleinschreibung erkannt.

### Fehlerbehebungen

- **Eine großgeschriebene E-Mail-Adresse wurde nicht erkannt.** In manchen Fällen, etwa wenn ein Handy den ersten Buchstaben großschrieb, schlug die Anmeldung fehl und beim Zurücksetzen des Passworts kam keine Mail an. E-Mail-Adressen werden jetzt unabhängig von Groß- und Kleinschreibung erkannt.

## v26.21.3

Einträge einer Warteliste lassen sich auf ihrer eigenen Seite löschen, egal in welchem Status.

### Fehlerbehebungen

- **Einträge einer Warteliste ließen sich auf ihrer eigenen Seite nicht löschen.** Gelöscht werden konnte ein Eintrag nur in der Liste und nur, solange er wartete oder eingeladen war. Die Seite des Eintrags bietet das Löschen jetzt in jedem Status an, für alle, die die Warteliste bearbeiten dürfen.

## v26.21.2

Eine abgelehnte Speicherung im Browser lässt sich auf der Anmeldeseite ändern. Datenschutzerklärung und Einwilligung werden nur noch erneut abgefragt, wenn sich ihr Text oder die Arten der gespeicherten Daten ändern. Geänderte Zeilen der rechtlichen Texte erscheinen formatiert.

### Fehlerbehebungen

- **Nach dem Ablehnen der Speicherung war keine Anmeldung mehr möglich.** Wer die Speicherung einmal abgelehnt hatte, sah auf der Anmeldeseite bei jedem Besuch nur eine Fehlermeldung und konnte die Wahl nicht ändern. Eine Schaltfläche unter der Meldung holt die Auswahl jetzt zurück, und nach der Zustimmung erscheint das Anmeldeformular.
- **Änderungen an den gespeicherten Daten verlangten eine neue Zustimmung von allen.** Kam in der Liste der im Browser gespeicherten Daten etwas hinzu, mussten alle erneut zustimmen, auf einer Seite, die keine Änderung nannte. Datenschutzerklärung und Einwilligung werden jetzt nur noch abgefragt, wenn sich ihr Text oder die Arten der gespeicherten Daten ändern, und die Seite nennt, was sich geändert hat.
- **Geänderte rechtliche Texte zeigten Formatierungszeichen.** Die Seite, auf der geänderten Nutzungsbedingungen oder einer geänderten Datenschutzerklärung zugestimmt wird, zeigte die geänderten Zeilen mit ihren Formatierungszeichen, etwa Rauten und Sternchen. Die Zeilen erscheinen jetzt so formatiert wie der Text selbst.

## v26.21.1

Beschreibungen der Prüfpunkte erscheinen beim Bewerten.

### Fehlerbehebungen

- **Beschreibungen der Prüfpunkte fehlten beim Bewerten.** Der Bewertungsbogen zeigte nur den Namen jedes Prüfpunkts, auch wenn eine Beschreibung hinterlegt war. Die Beschreibung erscheint jetzt unter dem Namen.

## v26.21.0

Themenfarben erscheinen dort, wo sie fehlten. Das Bearbeiten von Kommentaren ist sicherer. E-Mail-Adressen von Mitgliedern erreichen nur noch die, die das Mitgliederverzeichnis lesen dürfen. Mitglieder, die ihr Konto über einen Link einrichten, bleiben in ihrer Wache, und die Einwilligung wird auf jedem Weg hinein abgefragt. Prüfungen lassen sich mit Prüfern je Abschnitt planen, und nur diese bewerten sie dann. Abschnitte lassen sich beliebig tief verschachteln und verschieben, und Prüfpunkte können Bonuspunkte sein. Prüfungsbögen lassen sich einzeln mit Partnerwachen teilen. Kopiert wird von Partnern nur, was sie teilen, und das auch von Partnern auf anderen Installationen.

### Neue Funktionen

- **Prüfungen lassen sich mit Prüfern planen.** Nach dem Anlegen einer Prüfung werden auf einer Planungsseite die Prüfer jedes Abschnitts festgelegt, auch mehrere, und wer einen Abschnitt prüft, prüft auch alles darunter. Sobald Prüfer festgelegt sind, bewerten nur noch sie die Prüfung, jeder seine Abschnitte und die ohne Prüfer, auch die Protokollverwaltung.
- **Prüfungsbögen können Bonuspunkte haben.** Ein Prüfpunkt lässt sich in seinem Dialog als Bonus markieren. Er zählt abgehakt zur erreichten Punktzahl, aber nicht zur Höchstpunktzahl seines Abschnitts oder des Bogens, und hilft beim Erreichen der Bestehensgrenze.

### Verbesserungen

- **Die Bewertung nennt die nächste Station.** Nach „Geprüft & Beenden“ sieht der Prüfer den nächsten offenen Abschnitt in der Reihenfolge des Bogens und wer ihn dort bewertet. Nach dem letzten Abschnitt geht es beim ersten offenen weiter.
- **Abschnitte lassen sich beliebig tief verschachteln.** Ein Unterabschnitt kann eigene Unterabschnitte haben, so tief wie nötig, im Editor, beim Bewerten, in der Auswertung und in den PDFs. Ein Abschnitt lässt sich ausschneiden und mit allem darunter in einen anderen Abschnitt oder auf die oberste Ebene einfügen.
- **Die Prüfungsseite zeigt, was noch offen ist.** Bei jedem Mitglied einer Prüfung steht jeder Abschnitt als abgeschlossen oder offen, und beim Bewerten werden die noch nicht abgeschlossenen Abschnitte genannt. Eine Prüfung lässt sich wie die letzte Prüfung desselben Bogens planen.
- **Fragenkataloge lassen sich mit Partnern teilen.** In der Liste der Kataloge kann jeder eigene Katalog mit allen Partnerwachen geteilt und wieder zurückgezogen werden, geteilte Kataloge sind markiert. Die neue Berechtigung „Testkataloge teilen“, Teil der Testverwaltung, erlaubt das.
- **Prüfungsbögen lassen sich mit Partnern teilen.** In der Liste der Prüfungsbögen kann jeder eigene Bogen mit allen Partnerwachen geteilt und wieder zurückgezogen werden. Geteilte Bögen sind in der Liste markiert, und die neue Berechtigung „Protokolle teilen“, Teil der Protokollverwaltung, erlaubt das.

### Sicherheit

- **Namen in Erwähnungen erscheinen als Text.** Beim Bearbeiten eines Kommentars wurde der Name eines erwähnten Mitglieds als Teil der Seite gelesen statt als Text gezeigt. Jetzt erscheint er immer als Text.
- **Mitgliederlisten tragen keine E-Mail-Adressen mehr.** Seiten, auf denen nur ein Mitglied ausgewählt wird, etwa Inventar, Anwesenheit oder Sichtbarkeitsfilter, bekamen die E-Mail-Adresse jedes Mitglieds, und die Mitgliedermenüs zeigten sie an. Diese Adressen erreichen jetzt nur noch die, die das Mitgliederverzeichnis lesen dürfen, und Mitgliedermenüs zeigen nur Namen.
- **Kopieren von Partnern übernimmt nur Geteiltes.** Beim Kopieren eines Prüfungsbogens oder Wiki-Artikels von einer Partnerwache ließen sich Inhalte anderer Wachen derselben Installation erreichen, die nie geteilt wurden. Eine Kopie wird jetzt immer bei der Partnerwache geholt, die nur Geteiltes herausgibt.
- **Fragenkataloge öffnen sich nur in ihrer Wache.** Name, Beschreibung und Kategorien eines Fragenkatalogs einer anderen Wache ließen sich von allen öffnen, die Kataloge ansehen dürfen. Ein Katalog öffnet sich jetzt nur noch in der Wache, zu der er gehört.

### Änderungen

- **Die Einwilligung wird auf jedem Weg hinein abgefragt.** Wer über einen Link ein Passwort oder einen Passkey einrichtet, bekommt dieselbe Einwilligung wie beim Anmelden, und wer angemeldet ist und nie gefragt wurde, sieht sie einmal. Jede Antwort ist eine Schaltfläche derselben Art, und keine freiwillige Speicherung ist vorab eingeschaltet.
- **Eine Prüfung endet, sobald jeder Abschnitt geprüft ist.** Der Button „Prüfung abschließen“ entfällt: Wer den letzten offenen Abschnitt mit „Geprüft & Weiter“ oder „Geprüft & Beenden“ markiert, schließt die Prüfung des Mitglieds ab, und das Ergebnis wird gespeichert. Bis jeder Abschnitt markiert ist, auch die der anderen Prüfer, bleibt die Prüfung offen.

### Fehlerbehebungen

- **Feld-Vorlagen wurden Probemitgliedern gestellt.** Felder aus einer Vorlage für Profilfelder kamen auf das gerade gezeigte Formular, und das war beim Öffnen das der Probemitglieder. Felder aus einer Vorlage entstehen jetzt ohne Zielgruppe und werden danach jeweils den passenden Formularen gestellt.
- **Manche Themenfarben fehlten.** Auf vielen Seiten erschienen Hervorhebungen, Links, Hintergründe unter dem Mauszeiger, Fortschrittsbalken, Fehlermeldungen und Erfolgsmarkierungen ohne ihre Farbe. Jetzt erscheinen sie in den Themenfarben.
- **Ein Mitglied konnte von einem Prüfer festgehalten bleiben.** Verließ ein Prüfer die Bewertung, ohne sie zu schließen, konnte niemand sonst dieses Mitglied mehr bewerten. Das Festhalten endet jetzt nach vier Stunden.
- **Fragenkataloge von Partnern ließen sich nicht kopieren.** Das Kopieren eines Katalogs, den eine Partnerwache teilt, wurde immer abgelehnt. Jetzt entsteht eine Kopie mit allen Fragen.
- **Kopieren von Partnern einer anderen Installation schlug fehl.** Ein Prüfungsbogen oder Wiki-Artikel einer Wache auf einer anderen Installation ließ sich öffnen, aber nicht kopieren. Beides lässt sich jetzt kopieren.
- **Gruppen boten Mitglieder an, die sie nicht aufnehmen.** Die Auswahl zum Hinzufügen zu einer Gruppe, die auf Mitgliedstypen beschränkt ist, bot auch alle anderen an, und das Hinzufügen wurde abgelehnt. Jetzt stehen dort nur Mitglieder der Typen, die die Gruppe aufnimmt.
- **Die Bewegungsliste ließ ein zweites Stück derselben Art weg.** Tauschte ein Mitglied zwei Stücke eines Inventars, etwa zwei Hemden, zeigte die exportierte Liste nur eines davon. Jedes dieser Stücke bekommt jetzt eine eigene Spalte.
- **Mitglieder, die ihr Konto über einen Link einrichteten, blieben nicht in ihrer Wache.** In manchen Fällen landete ein Mitglied, das sein Konto über den Link aus der Mail eingerichtet hatte, immer wieder auf der Übersicht aller Wachen. Die gewählte Wache bleibt jetzt immer erhalten, und ein Mitglied mit nur einer Wache kommt direkt dorthin.

## v26.20.3

Protokolle behalten beim Bearbeiten ihre Stelle, und ihre Abschnitte und Prüfpunkte lassen sich sortieren.

### Verbesserungen

- **Abschnitte und Prüfpunkte eines Protokolls lassen sich sortieren.** Abschnitte, Unterabschnitte und Prüfpunkte wandern mit Pfeilen nach oben und unten, am Computer auch per Ziehen, jeweils innerhalb ihrer Ebene. Ein neuer Prüfpunkt öffnet mit dem Cursor im Namen.

### Fehlerbehebungen

- **Protokolle sprangen beim Bearbeiten nach oben.** Nach jedem neuen oder geänderten Abschnitt oder Eintrag rollte die Seite des Protokolls wieder nach oben. Jetzt bleibt sie an ihrer Stelle.
- **Ein geänderter Abschnitt rutschte nach oben.** In manchen Fällen stand ein Abschnitt nach dem Ändern an erster Stelle seines Protokolls. Abschnitte und Prüfpunkte behalten beim Ändern jetzt ihren Platz.

## v26.20.2

Der tägliche Nutzungsbericht geht wieder auf jeder Instanz hinaus.

### Fehlerbehebungen

- **Manche Instanzen schickten den täglichen Nutzungsbericht nie.** Eine Instanz, deren Berichtszeit in die letzten Minuten des Tages fiel, schickte nichts oder ließ Tage aus. Berichtszeiten liegen jetzt immer früh genug am Tag, um verschickt zu werden.

## v26.20.1

Wachen anderer Instanzen zeigen auf der Discovery-Seite ihr Logo. Die Logos kommen von dieser Instanz, ein Besuch der Seite erreicht also nie eine andere Instanz. Links zur öffentlichen Seite einer Wache führen nur noch zu Seiten, die es gibt. Die Kacheln auf der Discovery-Seite zeigen, was eine Wache öffentlich anbietet, und sehen für Wachen jeder Instanz gleich aus. Die Seite beginnt mit einer Karte, auf der jede Wache mit Namen steht. Wachen anderer Instanzen lassen sich wie Wachen dieser Instanz um eine Partnerschaft bitten. Anfragen und Antworten kommen als Benachrichtigung an.

### Verbesserungen

- **Kacheln zeigen, was öffentlich ist.** Auf der Discovery-Seite hat jede Kachel Chips für eine offene Warteliste, das Wiki, den Kalender und den Blog, die jeweils direkt dorthin führen, und zeigt die Adresse der Wache, wenn sie veröffentlicht ist. Wachen anderer Instanzen sehen aus wie Wachen dieser Instanz, nur die Adresse ihres Servers steht dabei.
- **Die Discovery-Seite beginnt mit der Karte.** Die Karte steht oben auf der Seite, jede Markierung trägt den Namen ihrer Wache, und die Suche darunter filtert Karte und Liste zugleich. Ein Klick auf eine Markierung öffnet die Kachel der Wache direkt unter der Karte, und die Adresse der Seite behält die Auswahl zum Teilen.
- **Partnerschaftsanfragen erreichen Wachen anderer Instanzen.** Eine Wache einer anderen Instanz lässt sich über die Discovery-Seite oder mit ihrem Verzeichnis-Code anfragen, genau wie eine Wache dieser Instanz. Ihre Verwaltung nimmt auf der Föderations-Seite an oder lehnt ab, gesendete Anfragen stehen dort mit ihrem Stand, und nach einer Ablehnung kann dieselbe Wache erst nach 30 Tagen wieder fragen.
- **Benachrichtigungen zu Partnerschaftsanfragen.** Wer die Föderation einer Wache verwaltet, wird über neue Anfragen benachrichtigt, die anfragende Wache über die Antwort. Die Benachrichtigung führt zur Föderations-Seite und geht auch per Mail raus, wo Benachrichtigungen per Mail eingeschaltet sind.

### Sicherheit

- **Discovery-Antworten kommen nur von der gefragten Instanz.** Eine Antwort auf einen Discovery-Ping wurde von jeder Instanz angenommen, die den Einmalcode des Pings kannte, nicht nur von der Instanz, an die er ging. Antworten anderer Instanzen werden jetzt abgelehnt.

### Fehlerbehebungen

- **Wachen anderer Instanzen hatten kein Logo.** Auf der Discovery-Seite erschienen Wachen anderer Instanzen ohne ihr Logo. Ihre Logos werden jetzt auf dieser Instanz aufbewahrt und von hier gezeigt, auch wenn die andere Instanz gerade nicht erreichbar ist.
- **Links zu öffentlichen Seiten, die es nicht gab.** Wachen auf den Discovery-Seiten anderer Instanzen konnten auf eine öffentliche Seite verlinken, die es nicht gab. Der Link wird jetzt nur gesendet, wenn die Wache eine öffentliche Seite hat.

## v26.20.0

Wachen, Verbände und die Instanz folgen jetzt denselben Regeln für Profilfragen, Speicher, Benachrichtigungen, Dokumente und Gruppen. Über zwanzig Sicherheitslücken wurden gefunden und geschlossen, von verborgenen Terminen bis zu Profilen, die jedes angemeldete Mitglied lesen konnte. Formulare haben Seiten, Verzweigungen, eine Vorschau und Entwürfe, an denen man später weiterarbeiten kann. Das neue Ablaufdatum erinnert rechtzeitig, und einzelne Termine einer Serie lassen sich absagen und zurückholen. Der Verband bekommt eigene Benachrichtigungen, einen Speicherverlauf und Dokumente wie eine Wache. Wachen ohne Mailserver können Leute mit Einmalpasswörtern aufnehmen. Beim Löschen einer Vorlage oder eines Felds bleiben alle Einträge erhalten. Und wenn Ember etwas ablehnt, sagt es jetzt, warum, auf Deutsch und mit einem einmaligen Fehlercode, der Entwicklern eine schnelle Identifizierung erlaubt. DeepSeek und Mistral wurden als KI-Anbieter hinzugefügt.

### Neue Funktionen

- **Profilfelder können ein Ablaufdatum haben.** Ein Profilfeld kann ein Datum halten, das abläuft, etwa einen Erste-Hilfe-Kurs oder einen Führerschein. Es wird gelb, wenn das Datum näher rückt, und rot, wenn es abgelaufen ist, und das Mitglied und seine Mitgliederverwaltung bekommen vorher eine Erinnerung.
- **Formulare können Seiten und Verzweigungen haben.** Ein Formular lässt sich in Seiten aufteilen, und jede Seite kann zur nächsten, zu einer späteren Seite oder direkt zum Absenden führen. Eine Frage mit einer Antwort kann die nächste Seite bestimmen, und die Auswertung zeigt, wie viele eine Frage gesehen haben.
- **Nicht abgesendete Formulare bleiben als Entwurf.** Ein begonnenes, nicht abgesendetes Formular bleibt erhalten und öffnet sich auf der Seite, auf der es verlassen wurde. Sehen können es nur die ausfüllende Person und wer sie betreut, und es wird gelöscht, wenn das Formular schließt.
- **Einzelne Termine lassen sich absagen und wiederherstellen.** Verantwortliche können gezielt den Termin absagen, den sie geöffnet haben, und eine ganze Serie abzusagen bleibt ein eigener, endgültiger Schritt. Ein abgesagter Termin lässt sich zurückholen, solange er noch bevorsteht, und alle Angemeldeten werden benachrichtigt.
- **Eine Seite zeigt die Hintergrundaufgaben des Servers.** Eine neue Seite unter Monitoring zeigt jede Aufgabe, die der Server selbstständig ausführt, etwa Mailversand, Erinnerungen und Aufräumen. Sie zeigt Rhythmus, letzten Lauf, Dauer und letzte Fehlermeldung, gezählt seit dem letzten Neustart.
- **Gruppen lassen sich zu Sets bündeln.** Gruppen lassen sich zu einem Set bündeln, etwa die Stufen einer Ausbildung, und ein Mitglied ist nur in einer Gruppe pro Set. Sets werden auf der Gruppenseite angelegt, und bei Wahl einer anderen Gruppe des Sets wechselt das Mitglied dorthin.
- **Einmalpasswörter für Wachen ohne Mail.** Die Administration einer Wache kann einem Mitglied auf seiner Mitgliederseite ein Einmalpasswort geben, und ohne Mailserver auch beim Anlegen im Assistenten. Es wird einmal zum Kopieren oder Drucken angezeigt und gilt sieben Tage, und beim ersten Anmelden wählt das Mitglied ein eigenes Passwort.
- **Alle Konten der Instanz in einer Liste.** Unter Konten findet die Administration der Instanz jedes Konto mit seinen Wachen, Verbänden, der letzten Anmeldung und seinen Anmeldewegen. Zweiten Faktor zurücksetzen, Passwort stilllegen und ein Einmalpasswort erstellen geht direkt dort.
### Verbesserungen

- **Zahlenspalten lassen sich nach Werten filtern.** Neben dem Bereich listet der Filter einer Zahlenspalte wie dem Alter die Werte ihrer Zeilen. Jeder Wert lässt sich einzeln ankreuzen.
- **Vorschau, Duplizieren und eine Abschlussnachricht.** Der Formular-Editor zeigt das Formular so, wie es ausgefüllt wird, samt Weg durch die Seiten. Formulare und Fragen lassen sich duplizieren, und nach dem Absenden kann eine eigene Nachricht mit Link erscheinen.
- **Fragen und Seiten lassen sich verschieben.** Fragen lassen sich innerhalb einer Seite oder auf eine andere ziehen, ebenso ganze Seiten. Wer den Editor mit ungespeicherten Fragen verlässt, wird gefragt, und beim nächsten Öffnen bietet Ember die Fragen wieder an.
- **Ausleihe funktioniert mit Partnern auf anderen Instanzen.** Partnerwachen auf verschiedenen Instanzen können Ausrüstung ansehen, anfragen, verleihen und zurückgeben wie Wachen auf einer Instanz. Beide Instanzen brauchen diese Version, und ein Partner erscheint in den Angeboten, sobald er aktualisiert hat.
- **Fehler führen zur betroffenen Frage.** Lassen sich Antworten nicht absenden, springt das Formular zur Seite mit dem Problem. Jede betroffene Frage ist markiert.
- **Abgesagte Termine sind überall gekennzeichnet.** Die kommenden Termine, der Monatskalender und der persönliche Kalender-Feed streichen einen abgesagten Termin durch und kennzeichnen ihn als abgesagt. Eine Anmeldung dazu wird nicht mehr angeboten.
- **SFTP- und SMB-Speicher arbeiten parallel.** Seiten mit vielen Bildern laden nicht mehr eine Datei nach der anderen, und Wachen auf demselben Verbund-Speicher teilen sich ihre Verbindungen. Im Test dauerten 32 Lesezugriffe neben einem großen Upload eine halbe statt vier Sekunden, und die Speicher-Seite der Hilfe beschreibt die Grenzen.
- **Klare Meldung bei nicht erreichbarem Speicher.** Antwortet der Speicher einer Wache nicht, erfahren die Leser, dass er gerade nicht erreichbar ist. Sie bekommen `503 Service Unavailable` statt eines allgemeinen Fehlers.
- **Bilder brauchen weniger Platz und laden schneller.** Die kleineren Größen von Profilbildern, Logos und Bildern im Wiki, im Quiz und bei Fundsachen werden als WebP gespeichert. Größen, die so groß wie das Original wären, werden nicht mehr abgelegt, und bereits hochgeladene Bilder bleiben unverändert.
- **Eine Terminankündigung bereitet den Beitrag vor.** „Als Neuigkeit ankündigen“ öffnet einen Beitrag mit Terminblock für den gewählten Tag und der Beschreibung des Termins. Ein kurzer Text nennt, was der Block nicht zeigt, etwa Anmeldefrist und Plätze, und alles lässt sich noch ändern.
- **Neuigkeiten können Terminblöcke zeigen.** Eine Neuigkeit oder ein Wiki-Artikel kann einen Termin als Terminblock zeigen, auch einen bestimmten Tag eines wiederkehrenden Termins. Leser außerhalb der Wache, etwa Partnerwachen oder der öffentliche Blog, sehen bei internen Terminen stattdessen einen kurzen Hinweis.
- **Anwesenheitsvorlagen können Mitgliedstypen enthalten.** Eine Vorlage kann neben Gruppen auch Mitgliedstypen nennen, und alle eines gewählten Typs stehen auf ihren Listen. Bei einer Liste aus einer Vorlage sind deren Typen und Gruppen vorausgewählt und lassen sich für diese Liste übernehmen oder ändern.
- **Die Discovery-Seite zeigt Wachen anderer Instanzen.** Die öffentliche Discovery-Seite unter `/discovery` zeigt auch die öffentlichen Wachen der anderen Ember-Instanzen, die diese kennt, jeweils mit ihrer Instanz und einem Link zu ihrer Seite dort. Ein Suchfeld findet Wachen aller Instanzen nach Name, Ort, Verband oder Instanz.
- **Die Einrichtung erklärt die Listung im Verzeichnis.** Der Schritt zur Sichtbarkeit bei der Einrichtung einer neuen Wache erklärt jede Wahl, auch die Listung nur auf dieser Instanz. Er zeigt, welche Angaben eine öffentliche Listung weitergibt, und wer die Voreinstellung unverändert speichert, hat den Schritt erledigt.
- **Gruppen lassen sich auf Mitgliedstypen beschränken.** Eine Gruppe lässt sich auf einige Mitgliedstypen beschränken, etwa Team und Manager, und nimmt niemanden sonst auf. Ändert sich der Typ eines Mitglieds, verlässt es die Gruppen, die nicht mehr passen, und seine Bearbeitungsseite listet sie vorher auf.
- **Gruppen und Tags stehen über den Berechtigungen.** Auf der Bearbeitungsseite eines Mitglieds stehen Gruppen und Tags als kompakte Chips über den Berechtigungen, und die Gruppen eines Sets sind eine einzige Auswahl. Gruppen für andere Mitgliedstypen erscheinen ausgegraut, mit den Typen, die sie aufnehmen.
- **Bearbeitete Kommentare zu Neuigkeiten sind gekennzeichnet.** Ändert jemand seinen Kommentar zu einer Neuigkeit, ist er als bearbeitet markiert. Bei Terminen, Wiki-Dateien und Board-Tickets war das schon so.
- **Hinweise auf Kommentare sind überall einheitlich.** Zitiert ein Hinweis einen langen Kommentar zu einer Neuigkeit oder Wiki-Datei, endet der Auszug mit „…“, wie bei Terminen und Board-Tickets. Wird jemand in einem Kommentar an einem Ticket erwähnt, nennt der Hinweis die Person, die ihn geschrieben hat, statt des Tickets.
- **Exporte geben Antworten einheitlich aus.** Mitgliederliste, Anmeldetabelle, Anwesenheitsliste, Terminliste und die Inventarlisten der Mitglieder zeigen Ja und Nein als Wörter in der Sprache der Wache. Daten stehen als Tage und Mitglieder mit Namen, wo manche Exporte bisher Rohwerte wie „true“ oder eine Mitgliedsnummer zeigten.
- **Feldtypen heißen überall gleich.** Jede Seite, auf der eine Wache eigene Felder anlegt, von Profilfragen bis zu Wartelisten, bietet die Typen unter denselben Namen an. Antworten sehen ebenfalls überall gleich aus, auch auf Anwesenheitslisten, an Board-Tickets und auf der öffentlichen Statusseite der Warteliste.
- **Board-Felder können Pflichtfelder sein.** Ein Board-Feld lässt sich als Pflichtfeld markieren, dann lässt sich sein Wert ändern, aber nicht leeren. Die Antworten eines Auswahlfelds werden wie überall eine pro Zeile eingetragen.
- **Terminvorlagen enthalten jetzt Anmeldefragen.** Im Editor für Terminvorlagen werden die Fragen zur Anmeldung angelegt. Es ist derselbe Editor wie an einem Termin.
- **Zahlenfelder der Ausrüstung nehmen Schritte unter eins.** Im Feldeditor lässt sich der Schritt eines Zahlenfelds der Ausrüstung auf einen Bruchteil wie 0,5 setzen. Das Feld nimmt dann Kommazahlen an.
- **Die Konfigurationshilfe nennt jede Einstellung.** Die Liste der Einstellungen und Umgebungsvariablen in der Hilfe kommt direkt vom Server. Sie zeigt auch die Grenzen für das Anmelden von Geräten, die älteren Ausweich-Mailanbieter und die verschlüsselten Speicher-Zugangsdaten, jeweils mit Schlüssel, Variable und Standardwert.
- **Benachrichtigungen des Verbands in der App.** Unter Verband → Benachrichtigungen stehen die Hinweise des Verbands, und ein Hinweis öffnet seine Seite und gilt dann als gelesen. Die Glocke im Menü des Verbands zählt die ungelesenen, und zurückgehaltene Erinnerungen kommen wieder, sobald die vorige hier gelesen ist.
- **Ablehnungen nennen den betroffenen Wert.** Wird etwas abgelehnt, zeigt die Meldung den Wert, um den es geht, in der Sprache der Lesenden. Das kann sein, wie viel Speicher des Verbands noch frei ist, wie viele Inhalte noch auf eine Gruppe beschränkt sind oder zu welcher Frage eine Antwort nicht passte.
- **Abläufe können den Erhalt automatisch bestätigen.** Jeder Ablauf auf der Seite der Abläufe hat einen Schalter, der den Erhalt für das Mitglied bestätigt, sobald ein Teil dort ankommt. Der Verlauf der Bewegung zeigt diesen Schritt als automatisch bestätigt, und andere Abläufe fragen weiter nach.
- **Der Verbandsspeicher hat einen Verlauf.** Die Speicher-Seite des Verbands zeigt jede Änderung: den eingerichteten Speicher, jede Entscheidung, jeden Umzug und jede abgelehnte Änderung. Ein Umzug, der für eine Wache angestoßen wird, steht auch im Verlauf dieser Wache.
- **Jede Speicher-Seite fragt, bevor Dateien umziehen.** Das Verschieben der Dateien einer Wache und das Aufgeben des Verbandsspeichers verlangen eine Bestätigung, wie es die Seiten der Wache und der Instanz schon taten. Alle drei Seiten zeigen dieselbe Übersicht und dieselbe Frage.
- **Abgelehnte Speicher-Änderungen werden festgehalten.** Wird eine Änderung am Speicher abgelehnt, steht das im Verlauf der Wache, des Verbands oder der Instanz, mit dem Grund, der angezeigt wurde.
- **Unterlagen Ausgeschiedener lassen sich gesammelt löschen.** Ein neuer Schalter auf der Dokumentenseite zeigt nur Dokumente von Personen, die alle ausgeschieden, archiviert oder gelöscht sind. Einzelne davon oder alle vom Filter gefundenen lassen sich auswählen und nach einer Rückfrage gemeinsam löschen.
- **Der Verband zeigt Dokumente wie die Wache.** Auf der Seite einer Person im Verband sind Dokumente Kacheln, die sich öffnen und in der Vorschau ansehen lassen, wie an der Wache. Ein dort abgelegtes Dokument nennt die Person, die es abgelegt hat.
- **DeepSeek und Mistral können Quizfragen schreiben.** DeepSeek und Mistral lassen sich als KI-Anbieter wählen, um Fragen und falsche Antworten zu generieren. Eigene Schlüssel und der Schlüssel der Wache funktionieren wie bei den anderen Anbietern.

### Sicherheit

- **Einträge für benannte Personen sind auf sie beschränkt.** Ein Formular, Termin, Blog-Beitrag oder Quiz für eine Liste benannter Mitglieder war für die ganze Wache sichtbar. Jetzt sehen ihn nur die benannten Personen und wer ihn verwaltet.
- **Verborgene Termine lassen sich nicht mehr direkt abrufen.** Ein Mitglied konnte Angaben, Anmeldungen und Kommentare eines verborgenen Termins direkt über seine Nummer abrufen, und die Anmeldezahlen zählten verborgene Termine mit. Ember antwortet jetzt, als gäbe es den Termin nicht, außer das Mitglied darf ihn sehen oder bearbeiten.
- **Partner auf derselben Instanz sehen nur Geteiltes.** Eine Partnerwache auf derselben Instanz konnte Quizze, Prüfprotokolle und Wiki-Artikel öffnen und Kommentare lesen und schreiben, die nie mit ihr geteilt wurden. Jetzt sieht sie dasselbe wie ein Partner auf einer anderen Instanz.
- **Partner können nur das geteilte Board ändern.** Eine Partnerwache, die ein geteiltes Board bearbeiten durfte, konnte Checklisten ändern, Tickets verschieben und Labels auf anderen Boards derselben Instanz vergeben. Ihre Änderungen sind jetzt auf das Board beschränkt, das mit ihr geteilt ist.
- **Hinweise auf beschränkte Einträge erreichen nur ihren Kreis.** In manchen Fällen ging die Benachrichtigung über ein neues Formular, einen Termin oder einen Blog-Beitrag an Mitglieder außerhalb des Kreises und zeigte den Titel. Jetzt erreicht sie nur, wer den Eintrag öffnen darf.
- **Die Aufnahme in eine Gruppe verlangt ihre Rechte.** Wer Gruppen verwalten durfte, konnte jeden, auch sich selbst, in eine Gruppe aufnehmen, deren Berechtigungen er nicht hatte. Dafür braucht es jetzt jede Berechtigung, die die Gruppe vergibt, und bei einer Gruppe mit Berechtigungen eine erneute Bestätigung.
- **Gruppen nehmen nur Mitglieder ihrer Wache.** Die Mitgliederliste einer Gruppe nahm Personen anderer Wachen an, wenn sie direkt an den Server geschickt wurden. Ember lehnt sie jetzt ab.
- **Registrierungscodes sind auf ihre Wache beschränkt.** Eine Instanzadministration, die in einer Wache arbeitete, konnte Registrierungscodes einer anderen Wache über ihre Nummer öffnen, löschen und ihre Gruppen ändern. Ein Code ist jetzt nur aus seiner eigenen Wache erreichbar.
- **Entwürfe der Instanz sieht nur die Instanzadministration.** Wer in einer Wache Neuigkeiten verwaltet, sah Entwürfe der Instanz schon vor ihrer Veröffentlichung. Jetzt sieht sie nur die Instanzadministration, bis sie veröffentlicht sind.
- **Wachen-Bewerbungen brauchen die Bestätigungsmail.** Die Bewerbung um eine neue Wache antwortete mit dem Code, der die Adresse bestätigt, sodass die Adresse auch ohne die Mail bestätigt werden konnte. Der Code kommt jetzt nur noch mit dieser Mail.
- **Kommentare entfernt nur die eigene Wache.** Wer Neuigkeiten verwaltet, konnte einen Kommentar zu einer Neuigkeit einer anderen Wache über seine Nummer entfernen. Das geht jetzt nur noch aus der eigenen Wache, bei Neuigkeiten der Instanz aus der Wache, in der der Kommentar geschrieben wurde.
- **Dateien einer Wache sind auf Mitglieder beschränkt.** Wer auf der Instanz angemeldet war, konnte Mediendateien, Bilder und Dokumente einer Wache öffnen, ihre Medien auflisten und ihren Verbund sehen, indem er die Wache angab. Jetzt antwortet Ember darauf nur Mitgliedern der Wache.
- **Einrichtungscodes für Authenticator-Apps gelten nur einmal.** Der Code, mit dem eine neue Authenticator-App bestätigt wurde, galt innerhalb seiner kurzen Gültigkeit noch für die nächste Anmeldung oder Bestätigung. Jetzt ist er verbraucht, sobald die App eingerichtet ist.
- **Vorlagen anderer Wachen lassen sich nicht übernehmen.** Wer Termine anlegen durfte, konnte die Anmeldefragen aus der Terminvorlage einer anderen Wache übernehmen, indem er ihre Nummer angab. Jetzt zählen nur die eigenen Vorlagen, und mit einer fremden entsteht kein Termin.
- **Schritte sind auf ihren Ablauf beschränkt.** Wer an einem Ablauf arbeiten durfte, konnte Schritte jedes anderen Ablaufs abhaken, bearbeiten, löschen oder mit einer Notiz versehen, auch in anderen Wachen und bei Ablaufvorlagen. Ein Schritt ist jetzt nur noch über seinen eigenen Ablauf oder seine Vorlage erreichbar.
- **Notizen an Schritten schreibt nur, wer Abläufe führt.** Jedes Mitglied der Wache konnte die Notiz an einem Schritt jedes Ablaufs schreiben oder ersetzen, indem es sie direkt an den Server schickte. Jetzt können das nur die, die Abläufe führen, wie es die Seite des Ablaufs schon andeutete.
- **Profilangaben sind auf Berechtigte beschränkt.** Jedes Mitglied der Wache konnte die Profilangaben anderer Mitglieder lesen und überschreiben, indem es die Anfrage direkt an den Server schickte. Jetzt dürfen das nur das Mitglied selbst, seine Erziehungsberechtigten und wer Mitglieder ansehen oder bearbeiten darf.
- **Fragen des Verbands achten ihre Sperren.** Eine Wache konnte Profilfragen ihres Verbands an deren Sperren vorbei beantworten, auch solche, die ihr vorenthalten oder dem Mitglied gar nicht gestellt waren. Auch die Mitgliederverwaltung des Verbands konnte Fragen jeder Wache beantworten, und jetzt durchläuft jede Antwort dieselben Sperren wie bei den eigenen Fragen der Wache.
- **Eine entfernte Gruppe öffnet keine Inhalte mehr.** Ein Termin, eine Vorlage, eine Neuigkeit, ein Formular, ein Quiz oder ein Wiki-Eintrag nur für eine Gruppe wurde für die ganze Wache sichtbar, sobald die Gruppe entfernt oder zum Tag wurde. Beides ist jetzt erst möglich, wenn nichts mehr auf die Gruppe beschränkt ist.
- **Instanzspeicher wird geprüft wie bei Wachen.** Beim Speichern lehnt die Instanz jetzt unvollständige Zugangsdaten und Adressen ab, die sie nicht erreichen darf. Liegen die Dateien auf einem Server im eigenen Netz, muss vor dem Umstellen `federation.allowPrivateHosts` gesetzt sein.
- **Verborgene Unterlagen brauchen Rechte für Mitgliederdokumente.** Ein verborgenes Dokument, das niemanden nennt, konnte jeder öffnen, der die eigenen Unterlagen der Wache lesen darf, sofern er seine Nummer kannte. Jetzt öffnet es nur, wer Mitgliederdokumente einsehen darf.
- **Tags und Aufbewahrung sind der Dokumentenverwaltung vorbehalten.** Wer nur Dokumente für sich selbst hochladen darf, konnte der Wache neue Tags anlegen und ein Dokument über die Mitgliedschaft hinaus aufbewahren lassen. Beides ist jetzt denen vorbehalten, die Dokumente verwalten.
- **Dateitypen werden am Inhalt erkannt.** Ein Dokument konnte sich als Bild oder PDF ausgeben, obwohl es etwas anderes war, und wurde dann so angezeigt. Jetzt entscheidet der Inhalt über den Typ, und eine Datei, deren Name etwas anderes behauptet, wird abgewiesen.
- **Eine Gruppe entfernen braucht ihre Rechte.** Wer Gruppen verwalten durfte, konnte eine Gruppe löschen oder in einen Tag umwandeln und so allen darin Berechtigungen nehmen, die er selbst nicht hatte. Dafür braucht es jetzt jede Berechtigung der Gruppe, und bei einer Gruppe mit Berechtigungen eine erneute Bestätigung.

### Änderungen

- **Einstellungen einer Frage stehen im Menü.** Alles außer „Pflichtfeld“ steht im Menü in der Ecke jeder Frage. Geänderte Einstellungen stehen als Etiketten unter dem Titel, und ein Knopf am Ende jeder Seite fügt neue Fragen hinzu.
- **Nach dem Absenden kommt eine Bestätigung.** Nach dem Absenden eines Formulars der Wache bestätigt eine Seite, dass es angekommen ist. Von dort geht es zurück zu den Umfragen und, wo erlaubt, zum Ändern der Antwort.
- **Die Vorlage Jugendflamme bietet „Keine“ an.** Die Schnellvorlage legt ein Auswahlfeld mit „Keine“ und den drei Stufen an, sodass jedes Mitglied genau eine Stufe hat. Das Datum, an dem die Stufe erreicht wurde, kommt wie bisher mit.
- **Die Mindestanzahl zählt Tage vor jedem Termin.** Ein Termin mit einer Mindestanzahl an Anmeldungen legt fest, wie viele Tage vor jedem Termin sie erreicht sein muss, statt einen festen Tag zu nennen. Einmalige Termine behalten ihre Frist, bei wiederkehrenden entfällt die alte und muss im Editor neu gesetzt werden.
- **Das Backend bekommt dreißig Sekunden zum Herunterfahren.** Die mitgelieferten Compose-Dateien und das Installationsskript geben dem Backend-Container eine `stop_grace_period` von 30 Sekunden, um laufende Anfragen zu beenden und gepufferte Statistiken und Protokollzeilen zu speichern. Eigene Compose-Dateien brauchen beim Backend dieselbe Einstellung.
- **Die E-Mail des Verbands ist anfangs aus.** Die Benachrichtigungs-E-Mail des Verbands erreicht nur noch, wer sie unter Verband → Benachrichtigungen einschaltet, wo sie anfangs aus ist. Bis dahin erscheinen seine Benachrichtigungen nur in der App.
- **Neue Wachen sind öffentlich gelistet.** Eine ab jetzt gegründete Wache erscheint von Anfang an auf der öffentlichen Discovery-Seite und bei anderen Ember-Instanzen. Abschalten lässt sich das bei der Einrichtung oder unter Föderation → Einstellungen, und bestehende, importierte und übertragene Wachen behalten ihre Einstellung.
- **Eine neue Installation fragt nach der ersten Wache.** Eine neue Instanz legt keine Wache namens „default“ mehr an. Nach der ersten Anmeldung benennt und gründet der Administrator die erste Wache, wird ihr Verwalter und kommt direkt in ihre Einrichtung, während bestehende Instanzen ihre Wachen behalten.
- **Kommentare stehen gesammelt in der Datenauskunft.** In der Datenauskunft stehen alle Kommentare einer Person in einem Abschnitt, ob zu Terminen, Neuigkeiten, Wiki-Dateien oder Board-Tickets. Jeder nennt, wozu er geschrieben wurde, und Benachrichtigungen, die auf einen Kommentar zeigen, öffnen ihn weiterhin.
- **Nur Verfasser ändern ihre Board-Kommentare.** Einen Kommentar zu einem Ticket ändert nur, wer ihn geschrieben hat, und entfernen kann ihn nur diese Person oder ein Board-Verwalter, nicht mehr jeder, der das Ticket bearbeiten darf. Leer speichern lässt sich ein Kommentar nicht mehr.
- **Hinweise an beobachteten Tickets nennen den Verfasser.** Der Hinweis auf einen neuen Kommentar an einem beobachteten Ticket nennt in der Sprache der Lesenden, wer ihn geschrieben hat. Er folgt der Einstellung für Kommentare statt der für Ticket-Updates, und über den eigenen Kommentar wird niemand mehr benachrichtigt.
- **Zahlenfelder nehmen nur ganze Zahlen.** Zahlenfelder von Anwesenheitslisten, Wartelisten, Ausrüstung und Board-Tickets nehmen ganze Zahlen, wie ihre Eingabefelder es schon nahelegten. Ein Ausrüstungsfeld mit einer Schrittweite unter eins nimmt weiter Kommazahlen, und gespeicherte Zahlen bleiben, wie sie sind.
- **Mitgliederfelder setzen ihre Grenzen durch.** Ein Mitgliederfeld einer Anwesenheitsliste oder eines Termins, das auf eine Gruppe, einen Mitgliedstyp oder ein Tag beschränkt ist, lehnt jeden außerhalb davon ab. Das gilt beim Speichern von Liste, Termin oder Vorlage und beim Beantworten einer Anmeldefrage, und Mitglieder, die schon im Feld stehen, bleiben.
### Fehlerbehebungen

- **Ohne Mail bekamen neue Mitglieder keinen Zugang.** Auf einer Instanz ohne Mail bekam ein neues Mitglied nie seinen Einrichtungs-Link, und der Assistent verlangte, einen Link weiterzugeben, den keine Seite zeigte. Jetzt kann die Administration der Wache stattdessen ein Einmalpasswort ausgeben.
- **Späte Absagen erscheinen auf offenen Anwesenheitslisten.** Wer nach dem Öffnen der Liste absagte oder seinen Platz zurückgab, stand darauf weiter als offen, bis jemand die Liste abglich. Jetzt erscheint die Person sofort als abgesagt, während von Hand markierte Einträge und geschlossene Listen unverändert bleiben.
- **Erneut angewendeter Speicher löschte Dateien.** Wurde ein Speicher angewendet, der schon in Benutzung war, etwa nur um das Passwort zu ändern, wurden die Dateien dort gelöscht. Ember erkennt jetzt, dass es derselbe Ort ist, und behält die Dateien.
- **Überschriften erscheinen nicht mehr als Spalten.** Überschriften und Abstände des Profilformulars erschienen als leere Spalten in der Mitgliederliste und ihrem Export. Jetzt werden sie ausgelassen.
- **Eigene Kommentare auf Partner-Boards lassen sich ändern.** Eigene Kommentare auf einem Board, das eine Partnerwache teilt, ließen sich nicht ändern oder entfernen. Das funktioniert jetzt, und zwischen zwei Instanzen geteilte Boards pausieren, bis beide diese Version haben.
- **Der Löschen-Knopf an Kommentaren erscheint richtig.** Wer Neuigkeiten oder das Wiki verwaltet, sah den Knopf zum Entfernen fremder Kommentare nicht, während Terminverwalter ihn dort sahen, wo das Entfernen dann scheiterte. Jetzt erscheint er für die Person, die den Kommentar geschrieben hat, und für alle, die diese Inhalte verwalten.
- **Adressen in Gruppen- und Tag-Listen stehen richtig.** In den Mitgliederlisten von Gruppen und Tags stand die Adresse von jemandem mit Profilbild neben dem Bild statt unter dem Namen. Jetzt steht sie bei allen unter dem Namen.
- **Umsortierte Optionen ändern keine Antworten mehr.** Wurden die Optionen einer Frage mit Antworten umsortiert oder umbenannt, konnte sich ändern, was diese Antworten aussagten. Antworten bleiben jetzt bei der gewählten Option, und das Entfernen einer gewählten Option fragt vorher nach.
- **Freiwillige Fragen blockieren das Absenden nicht mehr.** In manchen Fällen wurde ein Formular abgelehnt, wenn eine freiwillige Auswahl- oder Bewertungsfrage leer blieb. Dasselbe galt für eine Auswahl nur mit eigener Antwort, und beides wird jetzt angenommen.
- **Fragen und Optionen werden jetzt gemischt.** Die Einstellungen zum Mischen wurden gespeichert, beim Ausfüllen aber ignoriert. Jetzt wird gemischt, Fragen jeweils innerhalb ihrer Seite.
- **Exportierte Antworten zeigen den Text der Optionen.** Tabelle und PDF der Antworten zeigten jede Antwort so, wie sie gespeichert ist. Jetzt steht dort der Text der gewählten Optionen.
- **Fragen an eine Gruppe erscheinen in jedem Profil.** In manchen Fällen fehlte eine Frage, die eine Wache nur einer Gruppe stellt, wenn auch der Verband eigene Fragen stellt. Solche Fragen erscheinen jetzt immer und lassen sich beantworten.
- **Abgemeldete Mitglieder lassen sich wieder eintragen.** Nach einer Abmeldung oder Absage bot die Liste zum Eintragen in einen Termin das Mitglied nicht mehr an. Jetzt können die Verantwortlichen es wieder eintragen.
- **Abgemeldete Mitglieder können sich überall neu anmelden.** In manchen Fällen stand ein Mitglied, das seinen Platz zurückgegeben hatte, weiter als abgemeldet da und konnte sich nicht neu anmelden. In der Liste der kommenden Termine und auf der Seite des Termins geht das jetzt.
- **Wiederkehrende Termine halten ihre Tage auseinander.** Bei einem wiederkehrenden Termin konnte der Reiter Anmeldungen Antworten, Listen und Zahlen von einem anderen Tag als dem geöffneten zeigen, und das Abmelden konnte den Platz an diesem anderen Tag aufgeben. Jetzt bleibt der Reiter beim geöffneten Tag.
- **Knöpfe von Terminblöcken auf Seiten funktionieren.** Der Knopf eines Terminblocks auf einer Seite der Wache führte auf eine Seite, die es nicht gibt. Jetzt öffnet er den öffentlichen Kalender der Wache.
- **Terminblöcke auf Seiten behalten ihren Termin.** Beim Speichern einer Seite der Wache konnte der gewählte Termin eines Terminblocks verloren gehen und erschien dann als nicht mehr verfügbar. Die Blöcke behalten jetzt den gewählten Termin.
- **Die Liste der Profilfelder passt auf mittlere Bildschirme.** Zwischen Telefon und breitem Desktop drückte die Liste die Namen zusammen, bis sich die Zeilen überlagerten. Jetzt wechselt sie zu Kacheln, sobald die Tabelle nicht mehr passt.
- **Anmelden wird nur angeboten, wo es erlaubt ist.** Einem Mitglied konnte die Anmeldung zu einem Termin für einen Teil der Wache angeboten werden, und erst nach dem Drücken kam die Absage. Jetzt sehen den Knopf nur die, die sich anmelden dürfen, und alle anderen einen kurzen Hinweis, warum.
- **Wiederkehrende Termine nennen ihren tatsächlichen Rhythmus.** Die Seite eines monatlichen, vierteljährlichen oder jährlichen Termins nannte ihn wöchentlich. Jetzt steht dort, wie oft er sich wiederholt, wie in der Liste der Termine.
- **Eine Absage betrifft nicht mehr die ganze Serie.** Wurde ein wiederkehrender Termin abgesagt, von Hand oder wegen zu weniger Anmeldungen, fielen alle Termine aus, und alle Angemeldeten wurden benachrichtigt. Jetzt fällt nur der betroffene Termin aus, und die automatische Prüfung zählt nur seine Anmeldungen.
- **Der öffentliche Kalender kennzeichnet abgesagte Termine.** Die öffentliche Seite der Wache und ihr öffentlicher Kalender-Feed zeigten abgesagte Termine, als fänden sie statt. Jetzt sind sie als abgesagt gekennzeichnet.
- **Ein Neustart kostet keine Statistiken mehr.** Jeder Neustart verlor bis zu einer Stunde Seitenaufrufe, dazu die jüngsten Zahlen zum Datenverkehr, Antwortzeiten und Protokollzeilen. Jetzt wird alles gespeichert, bevor der Server anhält, sofern er die Zeit zum Herunterfahren bekommt.
- **WebP-Bilder lassen sich überall hochladen.** Ein WebP-Bild als Logo einer Wache oder als Ordnersymbol oder Bild im Wiki hochzuladen schlug fehl und entfernte manchmal das vorhandene Bild. WebP wird jetzt wie jedes andere Format angenommen.
- **Der Instanzspeicher funktioniert nach Rückkehr einer Wache.** Zog eine Wache mit eigenem Speicher zurück auf den Speicher der Instanz, konnte danach jede Datei der Instanz auf SFTP, SMB oder S3 fehlschlagen, bis Ember neu startete. Der Speicher der Instanz bleibt jetzt verfügbar.
- **Anwesenheitslisten behalten ihre gewählten Personen.** Eine Liste für ausgewählte Mitgliedstypen und Gruppen zeigte trotzdem die Gruppen der Vorlage, und der Abgleich mit dem Termin trug deren Mitglieder nach. Jetzt behält die Liste ihre Personen, auf dem Bildschirm, beim erneuten Abgleich und im PDF.
- **Der Anwesenheitsbericht nennt Typen richtig.** Die Überschrift des Berichts und seiner Vorschau zeigte einen Mitgliedstyp als „TEAM“ oder „GUARDIAN“. Jetzt stehen dort dieselben Namen wie auf dem Rest der Seite.
- **SMB-Speicher verbindet sich nach einem Abbruch neu.** In manchen Fällen schlug nach einem Abbruch der Verbindung zu einem SMB-Server jede Datei darauf fehl, bis Ember neu startete. Ember meldet sich jetzt auf der neuen Verbindung wieder an.
- **Geänderte Speicher-Einstellungen schließen alte Verbindungen.** Jede Änderung am Speicher einer Wache oder eines Verbunds ließ die Verbindung zum alten Server bis zum Neustart offen. Ersetzte Verbindungen werden jetzt geschlossen.
- **Löschen auf SFTP-Speicher scheitert nicht mehr.** In manchen Fällen gab das Entfernen einer Datei, die auf dem SFTP-Speicher schon fehlte, einen Fehler zurück. Jetzt gelingt es ohne Fehler, wie auf jedem anderen Speicher.
- **Animierte Logos zeigten nur ein Bild.** Ein animiertes GIF als Logo einer Wache und die Kachel eines GIFs im Wiki zeigten nur das erste Bild. Jetzt sind sie animiert.
- **Die Seite unter `/pitch` passt sofort aufs Handy.** In manchen Fällen blieben die Anwesenheitsknöpfe ihres Beispiels auf dem Handy in Desktop-Breite, bis der Bildschirm gedreht oder seine Größe geändert wurde. Jetzt wechselt die Seite gleich nach dem Laden ins Handy-Layout.
- **Eine unlesbare Nachricht stoppt keinen Postfach-Import mehr.** In manchen Fällen scheiterte der Import bei jedem Durchlauf an einer Nachricht, die der Mailserver nicht herausgab, bis das Postfach ausgesetzt wurde. Ember überspringt diese Nachricht jetzt und importiert den Rest.
- **Entfernte Seiten melden, dass sie fehlen.** Wer eine öffentliche Seite, einen Wiki-Artikel oder einen geteilten Link öffnete, den es nicht mehr gab, sah einen Fehler ohne Erklärung. Jetzt sagt die Seite, dass es sie nicht mehr gibt, und der Link-Dialog warnt, solange die öffentlichen Seiten der Wache ausgeschaltet sind.
- **Neuigkeitenblöcke behalten ihre Neuigkeit.** Beim Speichern einer Seite oder eines Artikels ging die gewählte Neuigkeit eines Neuigkeitenblocks verloren. Der Block behält sie jetzt und zeigt sie im aktuellen Stand, und die Suche bietet nur Neuigkeiten an, die alle Leser sehen dürfen.
- **Das Teilen eines Boards mit Partnern speichert wieder.** Das Speichern, welche Partnerwachen ein Board sehen, schlug fehl, sodass sich kein Board teilen ließ. Das funktioniert jetzt, und für jeden Partner lässt sich wählen, welcher Mitgliedstyp dort das Board sehen darf.
- **Verbandsmails nutzen die richtige Sprache und Zeit.** Die Benachrichtigungs-E-Mail des Verbands war immer auf Englisch, und ihre Versandzeiten wurden in UTC statt in Ortszeit gelesen. Jetzt richtet sie sich nach Sprache und Zeitzone der Heimat-Wache des Verbands.
- **Benachrichtigungen kommen nicht mehr doppelt.** In manchen Fällen erschien dieselbe Benachrichtigung zweimal, wenn zwei Personen im selben Moment dasselbe taten. Jetzt erscheint sie einmal.
- **Frühere Betreuende werden nicht mehr benachrichtigt.** Wer eine Wache verlassen hatte, bekam teils weiter Benachrichtigungen und E-Mails über die Mitglieder, die er früher betreut hat. Diese Benachrichtigungen kommen jetzt nicht mehr.
- **Quizze von Partnern auf anderen Instanzen öffnen sich.** Ein Quiz, das eine Partnerwache auf einer anderen Instanz geteilt hat, ließ sich nicht öffnen, sobald es Fragen enthielt. Jetzt öffnet es sich mit allen Fragen.
- **Benannte Partner auf derselben Instanz bekommen Geteiltes.** Eine Neuigkeit oder ein Termin, die mit benannten Partnerwachen geteilt waren, erreichten einen benannten Partner auf derselben Instanz nie. Jetzt erreichen sie jeden Partner, den sie nennen.
- **Kommentare bei Partnern auf anderen Instanzen funktionieren.** Eigene Kommentare zu einer Neuigkeit oder einem Termin einer Partnerwache auf einer anderen Instanz ließen sich nicht löschen. Manchmal ließ sich auch kein neuer Kommentar zu so einem Termin anlegen, und beides funktioniert jetzt.
- **Eigene Boards erscheinen nicht mehr beim Partner.** In manchen Fällen tauchte ein Board, das eine Wache mit einem Partner auf derselben Instanz teilt, in ihrer eigenen Liste der Boards dieses Partners auf. Die Liste zeigt jetzt nur, was der Partner teilt.
- **Partner-Tickets anderer Instanzen lassen sich abbestellen.** Wer ein Ticket auf einem Board einer Partnerwache auf einer anderen Instanz beobachtete, konnte das Beobachten nicht beenden. Das geht jetzt.
- **Links auf der Netzwerkkarte öffnen die richtige Wache.** Auf der Karte des Discovery-Netzes öffnete der Link zu einer Wache einer anderen Instanz eine Seite, die es nicht gab. Sobald beide Instanzen diese Version nutzen, öffnet er die öffentliche Seite der Wache.
- **Die Fußzeile verlinkt Discovery auch auf dem Handy.** Auf schmalen Bildschirmen fehlte in der Fußzeile der Link zum Wachen-Verzeichnis. Jetzt erscheint er bei jeder Breite.
- **Gruppen eines Mitglieds lassen sich zuverlässig ändern.** Die Auswahl von Gruppen auf der Bearbeitungsseite eines Mitglieds scheiterte für alle, die Mitglieder bearbeiten, aber keine Gruppen verwalten durften. Zwei Personen konnten sich außerdem gleichzeitige Änderungen an einer Gruppe zunichtemachen, darum speichert die Seite jetzt nur die Gruppen dieses einen Mitglieds.
- **Teilen mit ausgewählten Partnerwachen funktioniert.** Ein Termin oder eine Neuigkeit, die nur mit einigen Partnerwachen geteilt war, ließ sich nicht speichern. Jetzt wird mit den gewählten Partnern gespeichert.
- **Termine bearbeiten lässt Fragen öffentlich.** Beim Speichern eines Termins wurde bei jeder seiner Fragen „öffentlich“ ausgeschaltet, sodass sie aus dem öffentlichen Kalender verschwanden. Fragen behalten jetzt ihre Einstellung.
- **Anwesenheitsfelder ohne Vorgabe werden richtig angezeigt.** Im Vorlagen-Editor sah ein Anwesenheitsfeld ohne Vorgabewert aus, als hätte es einen, und beim Speichern landete ein leerer Text, eine Null oder ein Nein darin. Jetzt zeigt der Editor solche Felder ohne Vorgabe.
- **Der Anmeldeüberblick zeigt die Teilnehmergrenze.** Der Überblick über die Anmeldungen zeigte nicht, wie viele Plätze ein Termin hat. Jetzt steht die Grenze neben dem Termin.
- **Eingeschränkte Neuigkeiten zeigen ihr Schloss.** Eine Neuigkeit für nur einen Teil der Wache erschien ohne das Schloss, das sie kennzeichnet. Jetzt ist es in der Liste der Neuigkeiten und beim Eintrag zu sehen.
- **Neue Terminkategorien behalten alle Einstellungen.** Eine neue Kategorie wurde ohne die Zahl der angezeigten Termine und ohne „öffentlich“ gespeichert, sodass beides danach erneut gesetzt werden musste. Jetzt wird beides mit der Kategorie gespeichert.
- **Eine bearbeitete Terminkategorie behält ihren Platz.** Beim Speichern rückte eine Kategorie an den Anfang der Liste. Jetzt bleibt sie, wo sie war.
- **Eingeschränkte Formulare zeigen ihr Schloss.** In der Liste zum Ausfüllen erschien ein Formular für nur einen Teil der Wache ohne sein Schloss. Jetzt wird es angezeigt.
- **Gespeicherte Filter der Mitgliederliste bleiben erhalten.** Die aktuellen Filter der Mitgliederliste unter einem Namen zu speichern endete mit einem Fehler, und nichts blieb erhalten. Jetzt wird der Filter gespeichert und wie jeder andere wieder angeboten.
- **Schritte einer Ablaufvorlage können aufeinander warten.** Eine Abhängigkeit zwischen zwei Schritten einer Ablaufvorlage hinzuzufügen oder zu entfernen wurde abgelehnt, also konnte keine Vorlage eine haben. Jetzt werden Abhängigkeiten gespeichert, und jeder Schritt zeigt, worauf er wartet.
- **Schritte einer Ablaufvorlage behalten ihre Reihenfolge.** Neue oder bearbeitete Schritte kamen alle an den Anfang der Liste, sodass sich die Reihenfolge nach jeder Änderung verschieben konnte. Ein neuer Schritt kommt jetzt ans Ende, ein bearbeiteter bleibt an seinem Platz.
- **Leeren entfernt die Notiz eines Schritts.** Wer die Notiz eines Schritts in einem Ablauf leerte, behielt die alte Notiz. Jetzt wird sie beim Leeren entfernt.
- **KI-Quizfragen kommen vollständig an.** Neue Fragen für einen Katalog oder eine neue Fassung ausgewählter Fragen von der KI anzufordern schlug fehl, und Fragen, die doch ankamen, hatten keine Antworten. Jetzt kommen erzeugte Fragen an und werden vollständig gespeichert.
- **Freitext- und Bildfragen zeigen ihre Antworten.** In einem nur lesbar geöffneten Quizkatalog zeigten Freitext- und Bildfragen keine richtige Antwort. Jetzt nennen sie wie alle anderen die akzeptierten Antworten.
- **Korrekturen sind im Verlauf gekennzeichnet.** Stellte eine Kontrolle richtig, wer einen Gegenstand hat, sah das im Verlauf aus wie eine gewöhnliche Rückgabe. Jetzt sind solche Einträge als Korrektur markiert.
- **Ember nennt die Art, die im Weg steht.** Ließ sich eine Sammlung nicht in einen Bestand umstellen, weil darin noch Arten angelegt sind, erschien der Grund als unlesbarer Text. Jetzt steht dort die Art, die das verhindert.
- **Der Inventarschalter des Verbands zeigt seinen Stand.** Die Einstellung, dass ein Verband seine Ausrüstung in Ember führt, wirkte beim Öffnen der Inventareinstellungen immer ausgeschaltet. Jetzt zeigt sie den tatsächlichen Stand.
- **Abgewiesene unsignierte Mails nennen ihren Grund.** Im Importprotokoll eines Postfachs, das nur signierte Mails ablegt, erschien eine wegen fehlender, fremder oder ungültiger Signatur abgewiesene Nachricht als unlesbarer Text. Jetzt steht der Grund dort.
- **Die öffentliche URL-Kennung lässt sich entfernen.** Wurde in den Föderations-Einstellungen die URL-Kennung der öffentlichen Seite geleert, blieb die alte erhalten und war nach dem Neuladen wieder da. Jetzt entfernt ein leeres Feld sie.
- **Lesezeichen auf föderierten Boards erscheinen sofort.** Ein Lesezeichen auf der Seite der föderierten Boards blieb bis zum Neuladen unmarkiert, und ein zweiter Klick wollte das Board noch einmal merken. Jetzt erscheint das Lesezeichen sofort, und ein zweiter Klick entfernt es.
- **Erziehungsberechtigte sehen Ausrüstung wie das Mitglied.** Unter „Mein Inventar“ fehlten bei der Ausrüstung betreuter Mitglieder der Schritt eines Tauschs und das Bild, und für Stücke unterwegs gab es weiter Tausch und Verlustmeldung. Jetzt erscheint sie genau so, wie das Mitglied sie sieht.
- **Profilantworten werden bei der richtigen Frage gespeichert.** Stellten eine Wache und ihr Verband je eine Frage unter derselben Nummer, konnte die eigene Profilseite eines Mitglieds eine Antwort für beide zeigen. Sie speicherte sie nur bei der Frage der Wache, und jetzt behält jede Frage ihre eigene.
- **Konten ohne Adresse zeigen kein „(null)“ mehr.** Ein Konto mit Benutzernamen und ohne E-Mail-Adresse erschien in der Kontoauswahl der Administration und beim Zurücksetzen des zweiten Faktors mit „(null)“ hinter dem Namen. Jetzt steht dort nur der Name.
- **Hilfebeispiele zeigen jede vergebene Berechtigung.** In den Beispielen der Hilfe zu Mitglieder-, Mitgliedstyp- und Gruppenberechtigungen standen die Rechte für Anwesenheits- und Terminverwaltung als nicht vergeben da. Jetzt sind sie als vergeben angehakt.
- **Die Mitgliederliste markiert unvollständige Profile.** Wer eine Pflichtfrage im Profil offen gelassen hatte, sah in der Mitgliederliste aus wie alle anderen. Jetzt steht „Unvollständig“ neben dem Namen, beurteilt wie bei der Erinnerung im eigenen Profil.
- **Ehemalige Mitglieder verursachen keine Listenfehler mehr.** In manchen Fällen ließ ein ehemaliges Mitglied ohne Konto Berichte, Exporte, Inventarprüfungen, die Liste betreuter Mitglieder oder den Änderungsverlauf eines Profils mit einem Fehler abbrechen. Jetzt erscheint es mit Namen oder Nummer.
- **„Im Browser öffnen“ im Feed hat ein Ziel.** In manchen Fällen trug eine Benachrichtigung im RSS- oder Atom-Feed einen Knopf „Im Browser öffnen“ ohne Ziel. Jetzt öffnet er dieselbe Seite wie der Eintrag.
- **Anmeldefragen aus der Vorlage werden übernommen.** Ein Termin aus einer Terminvorlage übernahm deren Anmeldefragen nicht und manchmal stattdessen die einer anderen Vorlage. Jetzt übernimmt er die Fragen seiner eigenen Vorlage, und sie stehen schon vor dem Speichern im Editor.
- **Eine wiederholte Meldung von Sweego zählt einmal.** In manchen Fällen, wenn Sweego dieselbe Meldung über eine unzustellbare Mail erneut schickte, ging die Mail zweimal hinaus oder wechselte zu früh zum nächsten Anbieter. Jetzt erkennt Ember die Wiederholung und zählt sie nur einmal.
- **Antworten an den Verband werden geprüft.** Eine Antwort auf eine Profilfrage des Verbands wurde unabhängig von ihrem Inhalt gespeichert, etwa eine Auswahl, die es nicht gibt, oder ein ungültiges Datum. Jetzt wird sie geprüft wie Antworten auf die eigenen Fragen der Wache.
- **Der Mitgliederimport lässt unpassende Antworten weg.** Beim Import wurde eine Zelle wie eine unbekannte Auswahl, ein ungültiges Datum oder „vielleicht“ unter einer Ja/Nein-Frage so gespeichert, wie sie dastand. Jetzt wird sie ausgelassen, und Vorschau und Ergebnis nennen ihre Zeile.
- **Board-Felder weisen unpassende Werte ab.** Ein eigenes Feld an einem Board-Ticket ließ sich mit einem ungültigen Datum oder einer Auswahl speichern, die das Feld nicht anbietet. Jetzt werden solche Werte beim Speichern abgewiesen.
- **Datumsfelder von Anwesenheitslisten können mit heute beginnen.** Ein Feld einer Anwesenheitsvorlage, das mit dem heutigen Datum beginnen soll, wurde beim Speichern abgewiesen, weil es angeblich ein Datum erwarte. Jetzt lässt es sich wieder speichern, und neue Listen beginnen mit dem Tag, an dem sie angelegt werden.
- **Austragen aus einem beschränkten Feld funktioniert immer.** Wer sich in ein Feld eines Termins eingetragen hatte, das auf eine Gruppe, einen Mitgliedstyp oder ein Tag beschränkt ist, wurde nach dem Austritt beim Austragen abgewiesen. Jetzt funktioniert das Austragen immer.
- **Ja-Antworten erscheinen als Ja.** In manchen Fällen erschien ein Ja aus einer älteren Version bei den Feldern eines Termins und in Antworten auf Anmeldefragen als Nein. Jetzt steht dort überall Ja.
- **Board-Zahlenfelder können Null halten.** Eine 0 in einem Zahlenfeld eines Tickets leerte das Feld. Jetzt bleibt die Null stehen.
- **Anmeldeantworten halten sich an die Grenzen.** In manchen Fällen nahm das Feld einer Zahlenfrage Zahlen außerhalb ihres Bereichs, und eine auf eine Gruppe oder ein Tag beschränkte Mitgliederfrage bot alle an, sodass das Speichern scheiterte. Jetzt hält sich das Feld an den Bereich und bietet nur die Mitglieder an, die die Frage annimmt.
- **Ausrüstung des Verbandslagers öffnet sich an der Wache.** Ein Stück, das der Verband in seinem Lager führt und einer Wache geschickt hat, stand in ihren Listen und fand sich beim Scannen, aber beim Öffnen hieß es, es sei nicht vorhanden. Jetzt öffnet, gibt aus und meldet die Wache es wie jedes andere Stück.
- **Gleichzeitige Wahl eines Ablaufs wird gespeichert.** In manchen Fällen, wenn der Ablauf für ein Inventar an zwei Stellen gleichzeitig gewählt wurde, scheiterte eine davon mit dem Hinweis, der Eintrag sei schon vorhanden. Jetzt gelingen beide Speichervorgänge, und der letzte gilt.
- **Ausrüstung eines Mitglieds passt zur Liste der Bewegungen.** Ein Stück mit laufendem Tausch oder laufender Rückgabe nannte den Schritt, auf den noch gewartet wurde, sodass eine Jacke als zurückgenommen galt, obwohl das Mitglied sie noch hatte, und ein offener Ersatz gar nichts zeigte. Jetzt zeigt jedes Stück den letzten erledigten Schritt und wer an der Reihe ist, wie die Liste der Bewegungen.
- **Die Schnellprüfung zeigt den letzten erledigten Schritt.** Bei einer Inventarprüfung zeigte ein Stück mit laufendem Tausch oder laufender Rückgabe den Schritt, auf den noch gewartet wurde, sodass eine Jacke in der Hand als zurückgenommen galt und ein offener Ersatz einen Tausch anbot, der dann scheiterte. Jetzt zeigt die Schnellprüfung den letzten erledigten Schritt und wer an der Reihe ist, wie die Liste der Bewegungen.
- **Der Test des Verbandsspeichers verrät keine Netzdetails mehr.** Ein fehlgeschlagener Speichertest beim Verband zeigte den genauen Grund, etwa eine abgewiesene Verbindung oder eine Zeitüberschreitung, und verriet so zu viel über das Netz hinter der Adresse. Jetzt antwortet er so allgemein wie der Test einer Wache, und der genaue Grund steht im Protokoll der Instanz.
- **Dokumente Gelöschter wurden zu Unterlagen der Wache.** Wurde ein Mitglied oder sein Konto gelöscht, blieben seine Dokumente ohne Namen zurück, offen für alle, die die eigenen Unterlagen der Wache lesen dürfen. Jetzt wird der Rest mit dem Mitglied gelöscht, und was aufbewahrt wird, behält seinen Namen.
- **Uploads übergingen die Grenzen der Wache.** Dokumente, die von Hand oder über den Verband hochgeladen werden, und Dateien zu einer Verlustmeldung übergingen die Größengrenze für eine Datei und den Speicherplatz der Wache. Jetzt gelten beide, wie für Dokumente, die per Mail ankommen.
- **Abgeschaltete Dokumente blieben erreichbar.** Eine Wache mit abgeschalteter Dokumentenablage gab jedes Dokument und sein Vorschaubild weiter an alle, die die Adresse kannten. Bei abgeschalteter Ablage gibt Ember sie nicht mehr heraus, auch beim Verband.
- **Archivieren über den Verband ist vollständig.** Ein über die Mitgliederverwaltung des Verbands archiviertes Mitglied behielt Anmeldung, Rollen, Erziehungsberechtigte, Gruppen, Tags, Dokumente und Profilangaben. Jetzt tut das Archivieren dort dasselbe wie an der Wache und wird in denselben Fällen abgelehnt, etwa wenn noch Ausrüstung ausgegeben ist.
- **Links in Verbandsmails öffnen die richtige Seite.** Der Knopf in der Benachrichtigungsmail des Verbands öffnete eine Seite, die es nicht gibt, und die meisten Hinweise darin öffneten die Startseite einer Wache statt der Seite des Verbands, um die es ging. Sie öffnen jetzt die Seiten des Verbands, und zwar in dem Verband, um den es in der Mail geht.
- **Manche Hinweise öffneten nicht ihre Seite.** Ein Hinweis auf eine Leihanfrage, eine Speicherwarnung oder importierte Post, die noch abgelegt werden muss, tat in der App beim Öffnen nichts und öffnete aus einer Mail oder einem Feed die Startseite. Er öffnet jetzt die Leihanfrage, die Speicherseite und die Mitgliederdokumente.
- **Benachrichtigungseinstellungen ließen sich nicht mehr speichern.** Sobald der Schalter für Tausch-Anfragen auf der Seite der Benachrichtigungseinstellungen einmal betätigt war, scheiterte jede weitere Änderung auf dieser Seite beim Speichern. Der Schalter ist entfernt, da diese Hinweise längst zu Hinweisen über Bewegungen geworden sind, und die Seite speichert wieder.
- **Antworten der Wache und des Verbands wurden vertauscht.** Hatten eine Frage der Wache und eine des Verbands dieselbe Nummer, zeigten manche Profilseiten die eine Antwort unter der anderen und speicherten sie bei der falschen Frage. Jetzt hält jede Profilseite die beiden auseinander.
- **Verbandsverwalter ohne Wache konnten kein Profil speichern.** Wer die Mitglieder des Verbands verwaltet, aber zu keiner seiner Wachen gehört, konnte kein Profil speichern. Jetzt funktioniert es, und der Änderungsverlauf nennt die Person.
- **Feldverwalter kamen nicht an die Fragen des Verbands.** Wer die Profilfragen des Verbands bearbeiten, aber seine Mitglieder nicht sehen durfte, konnte die Liste der Fragen nicht öffnen. Jetzt öffnet sie sich.
- **Dem Verband ließen sich keine Abstände hinzufügen.** Ein Abstand verlangte einen Namen, den das Formular gar nicht zeigte. Abstände werden jetzt automatisch nummeriert, wie an der Wache.
- **Archivieren löscht auch Antworten an den Verband.** Wurde ein Mitglied archiviert, blieben seine Antworten auf die Fragen des Verbands erhalten, auch wenn eine Frage nicht zum Behalten markiert war. Jetzt werden sie gelöscht wie die der Wache.
- **Neue Fragen der Wache behalten „Bei Archivierung behalten“.** Eine Frage, die mit diesem Haken angelegt wurde, wurde ohne die Einstellung gespeichert. Jetzt wird der Haken von Anfang an gespeichert.
- **Mitglieder erfahren von Profiländerungen des Verbands.** Der Verband konnte das Profil eines Mitglieds über seine Mitgliederseite ausfüllen, ohne dass das Mitglied davon erfuhr. Jetzt bekommt es dann eine Benachrichtigung.
- **Neue Zugangsdaten des Verbandsspeichers wirkten nicht sofort.** Wurde nur das Passwort des Verbandsspeichers geändert, wurden Dateien in manchen Fällen bis zum Neustart von Ember noch mit dem alten geschrieben. Die neuen Zugangsdaten gelten jetzt sofort.
- **Alte Einstellungen eines Verbandsspeichers wurden nie gelöscht.** Zeigte ein Verband mit seinem Speicher woandershin oder gab ihn auf, blieben die alten Einstellungen samt Zugangsdaten dauerhaft erhalten. Sie werden jetzt gelöscht, sobald keine Wache mehr Dateien darauf hat.
- **Gescheitertes Speichern konnte den Verbandsspeicher entfernen.** In seltenen Fällen ließ ein Speichern, das auf halbem Weg scheiterte, den Verband ganz ohne eigenen Speicher zurück. Der bisherige Speicher bleibt jetzt, bis der neue gespeichert ist.
- **Ein abgelehnter Umzug stand als begonnen da.** Verschob ein Verband eine Wache, deren Dateien schon am richtigen Ort lagen, stand der Umzug im Verlauf der Wache trotzdem als begonnen. Jetzt stehen dort nur Umzüge, die tatsächlich beginnen.
- **Änderungen an Verbandsgruppen wurden teilweise gespeichert.** Wurde ein Teil einer Änderung an einer Mitgliedergruppe des Verbands abgelehnt, blieben die Teile davor trotzdem gespeichert, etwa ein neuer Name mit den alten Mitgliedern. Jetzt wird eine Änderung ganz gespeichert oder gar nicht.
- **Das Löschen einer Verbandsgruppe benachrichtigte niemanden.** Wer in einer Mitgliedergruppe des Verbands war, verlor beim Löschen der Gruppe ihre Rechte ohne Benachrichtigung. Jetzt kommt dieselbe Nachricht wie beim Herausnehmen aus einer Gruppe.
- **Verbandsgruppen zeigten Knöpfe, die immer scheiterten.** Wer die Mitgliedergruppen des Verbands nur ansehen darf, bekam trotzdem Anlegen, Löschen und das Ändern der Mitglieder angeboten, und der Server lehnte dann ab. Diese Knöpfe sehen jetzt nur noch die Verwalter des Verbands.
- **Doppelte Gruppennamen führten zu einem allgemeinen Fehler.** Gruppennamen einer Wache behielten Leerzeichen am Rand, und eine zweite Gruppe mit einem vergebenen Namen scheiterte ohne Begründung. Jetzt werden Namen bereinigt, und ein vergebener Name wird mit einer klaren Meldung abgelehnt, unabhängig von der Groß- und Kleinschreibung.
- **Der Speicherverlauf aktualisiert sich sofort.** Eine gescheiterte Änderung am Speicher oder ein Test des gespeicherten Speichers fehlte im Verlauf der Speicherseite, bis die Seite neu geladen wurde. Beides erscheint jetzt sofort, und die Eingaben bleiben im Formular.
- **Mitgliederseiten im Verband zeigten keinen Namen.** Die Seite einer Person im Verband trug nur „Mitglied“ als Titel. Jetzt steht dort ihr Name.
- **Gelöschte Vorlagen und Felder lassen die Listen bestehen.** Beim Löschen einer Anwesenheitsvorlage verschwanden alle Anwesenheitslisten, die mit ihr geführt wurden, und ein gelöschtes Feld nahm seine Antworten von jeder Liste mit. Jetzt wird beides archiviert, sodass die Listen Anwesenheit und Antworten behalten und weiter in Auswertungen und Stunden zählen.
- **Manchen PDFs fehlte das Logo der Wache.** In manchen Fällen kamen Anwesenheitslisten und -berichte, die Terminliste, Inventarlisten, Prüfprotokolle und die Mitgliederliste ohne das Logo der Wache heraus, und die Einrichtung der Wache fragte nach einem Logo, das schon hochgeladen war. Jetzt enthalten sie alle wieder das Logo.
- **Mails der Warteliste kamen nur auf Deutsch.** Familien auf der Warteliste einer englischsprachigen Wache bekamen Bestätigung, Erinnerungen und Warnungen trotzdem auf Deutsch. Jetzt folgen diese Mails der Sprache der Wache.

## v26.19.5

### Neue Funktionen

- **Der Installer hält Ember auf Wunsch aktuell.** Er richtet einen Cronjob ein, der jede Stunde die neueste Version holt, Ember damit neu startet und das abgelöste Image entfernt, und die Installationsseite bietet dasselbe als Schalter an. Die Hilfeseite zum Hosting zeigt die Zeile, um es von Hand einzurichten.

### Sicherheit

- **Die täglichen Zahlen verraten nicht mehr, von welcher Instanz sie kommen.** Die an einen Beacon gemeldeten Zahlen waren mit dem Schlüssel der Instanz signiert, sodass der Beacon den Absender erkennen konnte. Sie werden jetzt unsigniert gesendet, wie es die Beacon-Einstellungen immer versprochen haben.

### Fehlerbehebungen

- **Die Suche konnte nach einem Datenbank-Update Wörter übersehen.** In manchen Fällen fand die Suche im Wiki, in Dokumenten und auf Boards nach dem Wechsel auf eine neue PostgreSQL-Hauptversion Wörter wie solche mit „ae", „oe" oder „ue" nicht mehr. Ember baut die Suchindizes jetzt beim ersten Start nach einem solchen Wechsel neu auf.
- **Das Bearbeiten eines Formulars behält seine Antworten.** In manchen Fällen löschte das Speichern eines Formulars, das schon Antworten hatte, diese Antworten. Jetzt entfernt das Speichern nur die Antworten auf entfernte Fragen und fragt vorher nach, wenn es welche gibt.
- **Geänderte Daten im Änderungsverlauf waren schwer zu lesen.** Änderte sich ein Datum im Profil eines Mitglieds, zeigten die Seite des Mitglieds und die Liste der Änderungen beide Daten so, wie sie gespeichert sind, etwa 2026-03-31. Jetzt stehen sie als 31.03.2026 da, so wie im Profil.
- **Team-Mitgliedern und Managern wurden Erziehungsberechtigte statt ihrer betreuten Mitglieder angeboten.** Ihr Reiter für Beziehungen, auf der Seite des Mitglieds und beim Bearbeiten, hieß Erziehungsberechtigte und bot an, jemanden zuzuordnen, was für sie nicht möglich ist. Jetzt zeigt er die Mitglieder, um die sie sich kümmern, wie bei Erziehungsberechtigten.
- **Ein erneut ausgefülltes Formular konnte die frühere Antwort ersetzen.** Ein Formular für ein Mitglied, das man betreut, begann beim Ausfüllen immer leer, und ein zweites Absenden, für das Mitglied oder in manchen Fällen für sich selbst, konnte die bereits gegebene Antwort ersetzen, selbst bei einem Formular, dessen Antworten sich nicht ändern lassen. Die frühere Antwort öffnet sich jetzt zum Bearbeiten, wo das Formular es erlaubt, und bleibt sonst erhalten.
- **Das Ausblenden des Alters beim Geburtsdatum ließ sich nicht speichern.** Wer das Alter neben einem Geburtsdatumsfeld ausschaltete, konnte das Feld danach nicht mehr speichern. Die Einstellung wird jetzt gespeichert und beachtet.
- **Schnellvorlagen für Profilfelder ließen sich nicht hinzufügen.** Die meisten Schnellvorlagen in den Einstellungen der Mitgliederfelder, etwa die Adresse oder das Geburtsdatum, konnten ihre Felder nicht anlegen. Jetzt legen sie sie an, mit den richtigen Feldern als Pflichtfeld oder als nur von der Mitgliederverwaltung bearbeitbar markiert.

## v26.19.4

### Verbesserungen

- **Mehrtägige Termine zeigen in jeder Liste beide Enden.** Die Terminseite und die Liste zum Verwalten der Termine schreiben einen solchen Termin vom ersten Tag mit Uhrzeit bis zum letzten Tag mit Uhrzeit, sodass er nicht mehr so aussieht, als liefe er an jedem Tag von acht bis vier.

### Fehlerbehebungen

- **Ein mehrtägiger Termin schien an seinem ersten Tag zu enden.** Seine eigene Seite zeigte das Ende am Tag des Beginns. Jetzt steht dort der Tag, an dem er tatsächlich endet.

## v26.19.3

### Verbesserungen

- **Ein Tausch zeigt in der Liste der Bewegungen beide Größen.** Eine Zeile, die eine Größe gegen eine andere tauscht, zeigt die abgegebene und die gewünschte Größe nebeneinander, mit einem Pfeil dazwischen, sodass auf einen Blick klar ist, was getauscht wird.
- **Beim Auswählen des Ersatzteils ist die richtige Größe sofort zu sehen.** Die gewünschte Größe steht über dem Teil, das ausgewählt oder neu erfasst wird, und Teile im Lager in dieser Größe sind hervorgehoben und stehen oben.

### Änderungen

- **Pro Termin beantworten gibt es nur noch bei wiederkehrenden Terminen.** Der Schalter, eine Frage für jeden Termin einzeln zu beantworten, erscheint bei einem einmaligen Termin nicht mehr, denn dort gibt es nur einen Termin.
- **Termine → Verwalten zeigt die heutigen Termine nicht mehr oben an.** Die heutigen Termine und das Erfassen der Anwesenheit dafür finden sich auf der Seite Termine, die sich über die Seitenleiste öffnet.

### Fehlerbehebungen

- **Eine aus einem Termin erstellte Anwesenheitsliste trug alle Zusagen als anwesend ein.** Eine Zusage im Voraus zählte so schon als Kommen, und bei der Kontrolle blieb nichts mehr zu prüfen. Diese Zeilen bleiben jetzt offen, bis sie abgehakt werden.
- **Pflichtformulare und Pflichttests wurden von allen verlangt.** Ein auf bestimmte Gruppen beschränktes Formular oder ein solcher Test forderte trotzdem jedes Mitglied der Wache zum Ausfüllen auf. Jetzt werden nur die gefragt, für die es gedacht ist, und Erziehungsberechtigte für die Mitglieder in ihrer Obhut.
- **Eine beim Bearbeiten eines Kommentars ergänzte Erwähnung benachrichtigte niemanden.** Nur Erwähnungen im ursprünglich geschriebenen Kommentar kamen an, ein kurz darauf ergänzter Name blieb also unbemerkt. Beim Bearbeiten ergänzte Erwähnungen benachrichtigen jetzt, bereits vorhandene werden nicht erneut gemeldet.

## v26.19.2

### Verbesserungen

- **Wenn etwas schiefgeht, steht jetzt da, was.** Statt "Das hat nicht funktioniert" benennt eine Fehlermeldung, was passiert ist, ob du es selbst beheben kannst oder ob es an Ember liegt, und was als Nächstes zu tun ist. Sieht es nach einem Fehler in Ember aus, bietet dieselbe Meldung an, ihn zu melden, und die Meldung erreicht die Betreiber deiner Installation mit allem, was sie zum Auffinden brauchen.
- **Ist der Fehler eine Regel, wird nicht mehr um eine Fehlermeldung gebeten.** Etwas, das du nicht darfst, ein bereits vergebener Name, eine zu große Datei: Das steht jetzt klar da, ohne Melde-Knopf. So sind die Meldungen, die ankommen, auch die, die sich zu lesen lohnen.
- **Was geklappt hat, wird nicht mehr als Fehlschlag gemeldet.** Speichern, Löschen, Einladen und Übergeben meldeten einen Fehlschlag, wenn nur die Liste dahinter nicht neu geladen werden konnte, und viele haben es daraufhin ein zweites Mal gemacht. Beides wird jetzt unterschieden, und eine Ansicht, die nur veraltet ist, sagt das auch.
- **Jeder Fehler trägt einen kurzen Code.** Eine Meldung, die sagt, dass etwas schiefgegangen ist, zeigt jetzt auch einen Code wie F-021, kurz genug, um ihn am Telefon vorzulesen, und er geht in die Fehlermeldung mit ein. Wer sich das ansieht, wird damit auf genau die eine Stelle geführt statt auf eine Beschreibung dessen, was du getan hast.
- **Fehlermeldungen sind auf Deutsch.** Der Satz, der benennt, was schiefgegangen ist, kam bisher auf Englisch an, wo er vom Server selbst stammte. Er ist jetzt durchgehend auf Deutsch, und was noch nicht übersetzt ist, wird weiterhin angezeigt statt verschluckt.

- **Vergangene Termine haben einen eigenen Reiter.** Beide Terminlisten trennen jetzt, was kommt, von dem, was vorbei ist. Eine Wache, die seit Jahren läuft, liest nicht mehr jahrelange erledigte Termine durch, um den nächsten zu finden. Ein Serientermin bleibt bei den kommenden, solange er noch stattfindet, und steht dort mit dem Datum, an dem er das nächste Mal fällt.
- **Die Terminlisten lassen sich durchsuchen, auf einen Zeitraum eingrenzen und seitenweise laden.** Jede Liste auf beiden Seiten nimmt eine Suche, eine Kategorie sowie ein Von und ein Bis, lädt in Seiten statt alles auf einmal und behält die Auswahl in der Adresse. Die Liste, die du gerade siehst, lässt sich damit als Lesezeichen sichern oder weitergeben.
- **Die Terminübersicht liest sich nach Datum.** Termine, die einmal stattfinden, stehen in einer Liste in der Reihenfolge, in der sie fallen, und zeigen jeweils ihre Kategorie. Serientermine haben einen eigenen Block. Eine Kategorie zu wählen ist jetzt ein Filter statt einer Überschrift, zu der man scrollt.
- **Eine geschlossene Umfrage lässt sich wieder öffnen.** Das Menü einer geschlossenen Umfrage bietet jetzt an, sie wieder zu öffnen. Eine Umfrage aus der letzten Saison lässt sich damit erneut stellen, ohne sie ein zweites Mal zu schreiben.
- **Die Antworten einer Umfrage lassen sich verwerfen.** Das Menü bietet an, alle gesammelten Antworten zu löschen. Die Umfrage und ihre Fragen bleiben bestehen. Ein Probelauf oder eine Runde, die an die falschen Leute ging, lässt sich so zurücksetzen und noch einmal stellen, und wer vorher geantwortet hat, darf erneut antworten.
- **Eine abgelaufene Umfrage sagt, wann sie abgelaufen ist.** Die Kachel in der Liste der Wache trägt das Datum, an dem sie geschlossen hat, und die Seite hinter dem Link sagt, seit wann sie keine Antworten mehr annimmt, statt nur, dass sie zu ist.
- **Die Einstellungen einer Umfrage werden beim Ändern gespeichert.** Name, Daten, Reichweite und Schalter werden in dem Moment gesichert, in dem du sie änderst. Eine Umfrage, die weiter reicht als gedacht, hängt damit nicht mehr an einem vergessenen Klick. Die Fragen warten weiterhin auf Speichern, und die Seite sagt das auch.

### Sicherheit

- **Die Anmeldung verrät nicht mehr, wer hier ein Konto hat.** Eine falsche Adresse, ein falsches Passwort und ein Konto, das sich anders anmeldet, antworten jetzt genau gleich. Damit lässt sich über das Anmeldeformular nicht mehr herausfinden, welche Adressen hier registriert sind. Dasselbe gilt jetzt für Bestätigungslinks, die Anmeldung mit Passkey, Gerätecodes und die Schritte für den zweiten Faktor.

### Änderungen

- **Die Anmeldeseite sagt nicht mehr, wenn ein Konto sich ohne Passwort anmeldet.** Genau diese Unterscheidung von einem falschen Passwort machte das Formular zu einer Liste der Konten. Wer sich mit einem Passkey anmeldet, nutzt wie bisher die Schaltfläche dafür.

### Fehlerbehebungen

- **Die Bestätigung deiner Identität nannte den falschen Grund.** Die zusätzliche Bestätigung vor einer sensiblen Änderung sagte "Passwort falsch" oder "Ungültiger Code", egal was wirklich passiert war. Zu viele Versuche, eine abgelaufene Bestätigung und ein Konto ohne eingerichteten Faktor lasen sich alle wie ein Tippfehler. Jetzt steht jeweils da, was tatsächlich schiefgegangen ist.
- **Manche Fehlermeldungen kamen auf Englisch an.** Meldungen, die vom Server selbst stammten, wurden unverändert angezeigt, sodass dir mitten auf einer deutschen Seite ein englischer Satz begegnete. Sie sind jetzt alle übersetzt.

- **Eine Zwischenüberschrift bei den Profilfeldern wurde als Eingabefeld dargestellt.** Das Formular für ein neues Mitglied und das Formular, das Erziehungsberechtigte für ihre Kinder ausfüllen, zeigten jede Überschrift, unter der die Wache ihre Fragen geordnet hat, als eigenes leeres Feld. Beide stellen die Fragen jetzt so dar wie der Rest des Produkts, mitsamt Überschriften und in der Reihenfolge, die die Wache festgelegt hat.
- **Erziehungsberechtigte konnten Fragen beantworten, die der Mitgliederverwaltung vorbehalten sind.** Auf der Seite für ihre Kinder wurde eine Frage, die sie nur lesen dürfen, wie jede andere zum Ausfüllen angeboten. Sie wird jetzt ausgefüllt und schreibgeschützt angezeigt.
- **Ein monatlicher oder vierteljährlicher Termin öffnete sich am falschen Tag.** Ohne Tag in der Adresse zeigte er den nächsten Termin mit passendem Wochentag statt den Tag, an dem er tatsächlich stattfindet. Anmeldungen, Anwesenheit und die Fragen auf dieser Seite gehörten damit zu einem Tag, an dem der Termin nicht stattfindet. Er öffnet sich jetzt am nächsten tatsächlichen Termin, Ferien der Wache und das Ende der Serie eingerechnet.
- **Eine öffentliche Umfrage war unter der ausgegebenen Adresse nicht erreichbar.** Die angebotene Adresse einer für alle offenen Umfrage enthielt den lesbaren Namen der Wache, angenommen wurde aber nur die Adresse mit ihrer Kennung. Jeder Link, den man von der Umfrage selbst kopiert hatte, führte damit ins Leere.
- **Eine Wache, die außer einer Umfrage nichts öffentlich hatte, zeigte gar nichts.** Eine für alle offene Umfrage wird im Rahmen der Wache dargestellt. Eine Wache ohne öffentliche Seiten, Wiki, Kalender, Warteliste und Blog gab jedoch nichts über sich preis, sodass die Seite der Umfrage für alle Empfänger leer blieb.
- **Eine Auswahlfrage mit einer genauen Anzahl ließ sich nicht speichern.** Die Einstellung "genau" bei einer Frage mit mehreren Antworten wurde beim Speichern abgelehnt, und die Umfrage kam ohne Erklärung unverändert zurück.
- **Die Kachel einer Umfrage zeigte "offen", obwohl das Enddatum vorbei war.** Die Liste wies eine Umfrage als antwortbereit aus, während ihre eigene Seite allen Besuchern sagte, sie sei geschlossen: Die Kachel las nur, ob jemand sie von Hand geschlossen hatte. Sie liest jetzt auch die Daten und sagt außerdem, wenn eine Umfrage noch nicht begonnen hat.

## v26.19.1

### Verbesserungen

- **Zeilen und Karten, die eine Seite öffnen, lassen sich in einem neuen Tab öffnen.** Einträge in den Listen der Wache verhalten sich jetzt wie die Links, die sie immer schon waren: mit der mittleren Maustaste in einem eigenen Tab öffnen, mit der rechten die Adresse kopieren, mit der Tastatur erreichen und als Link vorgelesen bekommen. Am Klick selbst ändert sich nichts.
- **Das öffentliche Wiki sieht aus wie das Wiki selbst.** Öffentlich zugängliche Ordner und Artikel werden jetzt so dargestellt, wie die Mitglieder der Wache sie sehen: dieselben Einträge, dieselben Suchergebnisse, die Bilder, die die Wache ihren Ordnern gegeben hat, und die Vorschau, die ein Foto oder ein Dokument auf seiner eigenen Kachel zeigt. Auch der Wechsel zwischen Kacheln und einzeiligen Einträgen steht zur Verfügung.
- **Ein geteilter Link auf eine öffentliche Seite sagt, worum es geht.** Der Kalender, ein Blog-Beitrag, ein Wiki-Artikel und die Warteliste tragen jetzt einen eigenen Namen und eine kurze Beschreibung. Ein in einen Chat eingefügter Link zeigt damit eine Vorschau dieser Seite samt Logo der Wache statt der immer gleichen namenlosen Karte.
- **Öffentliche Seiten kommen vollständig an.** Die Seiten einer Wache, ihr Kalender, ihre Blog-Beiträge und ihre Wiki-Artikel werden jetzt fertig vom Server ausgeliefert, statt einen Ladekreis zu zeigen, bis der Browser sie geholt hat. Erst dadurch sehen Suchmaschinen auch, was darauf steht.
- **Datumsangaben auf öffentlichen Seiten gelten für die Wache.** Ein Termin, ein Blog-Beitrag und ein Wiki-Artikel zeigen Datum und Uhrzeit jetzt überall nach der Uhr der Wache, sodass ein Termin um sieben Uhr abends auch für eine Leserin in einem anderen Land sieben Uhr heißt.

### Fehlerbehebungen

- **Das öffentliche Wiki führte auf unleserliche Adressen zurück.** Ein Ordner oder ein Artikel im öffentlichen Wiki führte auf eine Adresse mit der internen Kennung der Wache statt mit ihrem Namen, sodass man von der lesbaren Adresse weggeführt wurde und beim Teilen den falschen Link kopierte. Alle Links auf den öffentlichen Seiten verwenden jetzt den lesbaren Namen, sofern die Wache einen hat.

## v26.19.0

### Neue Funktionen

- **Eine Umfrage oder ein Kontaktformular lässt sich per Link verschicken.** Jede Umfrage und jedes Kontaktformular hat einen eigenen Link, der sie auf einer eigenen Seite öffnet, mit nichts darum herum außer dem Namen der Wache. Wer den Link hat, kann antworten; er steht in keinem Menü und wird von Suchmaschinen nicht erfasst. Ein neuer Link lässt sich jederzeit erzeugen und beendet jede Kopie des bisherigen.
- **Ein öffentliches Formular kann nur noch über seinen Link erreichbar sein.** Eine Umfrage und ein Kontaktformular sind standardmäßig öffentlich erreichbar, was sie brauchen, um auf einer öffentlichen Seite zu stehen. Abgeschaltet antworten sie nur noch über ihren Link: Die eigene Adresse funktioniert nicht mehr, sodass ein neuer Link tatsächlich jeden bisher vergebenen Weg hinein beendet. Die Einstellung steht beim Bearbeiten bei den übrigen Einstellungen des Formulars.
- **Eine Seite kann nur über ihren Link erreichbar sein.** Neben Entwurf und Veröffentlicht lässt sich eine Seite jetzt so stellen, dass sie für alle offen ist, die ihren Link haben. Eine solche Seite fehlt im Menü der Wache und in ihrer Sitemap, und sie steht für sich: ohne Seite darüber und ohne Seiten darunter. Der Link lässt sich ebenso ersetzen.
- **Ein Mitglieder-Feld am Termin kann pro Datum gefüllt werden.** Ein Termin-Feld, das Mitglieder benennt, kann für jeden Tag einer Terminreihe einen eigenen Eintrag halten, sodass darin stehen kann, wer diese Woche fährt und wer nächste. Ohne die Einstellung gilt ein Eintrag wie bisher für die ganze Reihe.

### Verbesserungen

- **Wer in einem Mitglieder-Feld steht, steht auf der Anmeldeliste des Termins.** Wer in einem Termin-Feld eingetragen ist, das Mitglieder benennt, nimmt teil: Die Person steht auf der Anmeldeliste, wird mitgezählt, und der Termin erreicht ihren Kalender und ihr Kalender-Abonnement. Der Platz ist sofort bestätigt und wird zurückgegeben, indem der Name aus dem Feld genommen wird, nicht durch Abmelden.
- **Das Kalender-Abonnement reicht ein Jahr zurück.** Bisher blieb nur die letzte Woche darin, sodass sich nicht nachschlagen ließ, was im vergangenen Herbst war. Es umfasst jetzt ein Jahr in beide Richtungen.
- **Wird eine Umfrage auf ihren Link beschränkt, steht dabei, wo sie noch eingebunden ist.** Eine Umfrage, die auf einer Seite steht, lässt sich dort nicht mehr beantworten, sobald sie nur noch über ihren Link erreichbar ist. Beim Umstellen werden jetzt die Seiten genannt, die sie noch zeigen, und diese Seiten weisen darauf hin, bis jemand sie dort entfernt.
- **Bewertung, Rangfolge und Skala lassen sich in einer öffentlichen Umfrage beantworten.** Eine öffentliche Umfrage bot diese drei Fragearten beim Erstellen an, zeigte beim Ausfüllen aber nichts dazu, sodass sich nur Text-, Datums- und Auswahlfragen beantworten ließen. Alle sechs Arten funktionieren jetzt überall, wo eine Umfrage beantwortet wird.

### Fehlerbehebungen

- **Eine öffentliche Umfrage konnte einen Absenden-Knopf anbieten, der nie funktionieren konnte.** Eine Umfrage, die vor ihrer Freigabe auf eine öffentliche Seite gestellt oder nach dem Schließen dort gelassen wurde, zeigte alle Fragen und einen Absenden-Knopf, und das Absenden endete mit der Bitte, es noch einmal zu versuchen. Eine solche Umfrage sagt jetzt klar, dass sie noch nicht offen oder bereits geschlossen ist, und bietet nichts zum Ausfüllen an.
- **Ein Link auf eine andere Seite führte ins Leere.** Eine Karte, die auf eine andere Seite der Wache zeigte, verlor ihr Ziel beim Speichern, sodass jede von ihnen einen Platzhaltertitel zeigte und beim Klicken nirgendwohin führte. Karten behalten ihr Ziel jetzt und folgen ihm, wenn eine Seite umbenannt oder verschoben wird.
- **Öffentliche Seiten wurden auch nach dem Abschalten weiter ausgeliefert.** Wurden die öffentlichen Seiten einer Wache abgeschaltet, verschwanden sie aus dem Menü und aus der Sitemap, wurden aber weiter an jeden ausgeliefert, der die Adresse noch hatte. Die Einstellung wird jetzt bei jedem Abruf einer Seite berücksichtigt, über ihre eigene Adresse ebenso wie über einen verschickten Link.
- **Ein wiederkehrender Termin zeigte nur seinen nächsten Tag.** Die Terminübersicht behielt je Termin nur einen Eintrag und verwarf die übrigen, sodass ein wöchentlicher Dienst eine einzige Zeile blieb, egal wie weit man blätterte, und Nachladen nichts ergänzte. Die Liste läuft jetzt Tag für Tag, zehn auf einmal.
- **Formulare für die Öffentlichkeit standen in der internen Liste.** Unter `/station/forms` standen auch Umfragen und Kontaktformulare, die für eine öffentliche Seite geschrieben wurden, und ließen sich von dort per Link verschicken. Dort stehen jetzt nur noch die internen Umfragen der Wache.
- **Bei öffentlichen Formularen wurden Einstellungen angeboten, die nichts bewirken konnten.** Bei einer Umfrage oder einem Kontaktformular, das ohne Anmeldung beantwortet wird, ließen sich weiterhin "Antworten änderbar" und "Antwort erwartet" setzen, was ohne bekannte Person beides nicht funktioniert. Beides wird jetzt nur noch dort angeboten, wo man sich zum Antworten anmeldet.
- **Bei Formularen ohne Anmeldung ließ sich einstellen, wer antworten darf.** Ein Kontaktformular und eine Umfrage auf einer öffentlichen Seite boten dieselbe Auswahl aus Mitgliedsarten, Gruppen, Tags und einzelnen Personen wie eine interne Umfrage, und nichts wertete sie aus: Wer den Link hatte, konnte in jedem Fall antworten. Die Auswahl erscheint jetzt nur noch bei Umfragen, die Mitglieder der Wache beantworten.
- **Der Weg zurück aus den Ergebnissen einer öffentlichen Umfrage führte zur falschen Liste.** Aus den Ergebnissen einer Umfrage von einer öffentlichen Seite ging es zurück zur internen Umfrageliste, in der sie gar nicht steht. Es geht jetzt zurück zu der Liste, aus der sie geöffnet wurde.
- **Eine Seite unter einer unveröffentlichten Seite war öffentlich.** Eine veröffentlichte Seite unterhalb einer nicht veröffentlichten ließ sich weiterhin über eine Adresse öffnen, die den Namen der unveröffentlichten Seite enthielt, und stand in der Sitemap. Eine Seite ist jetzt nur öffentlich, wenn alles darüber es auch ist.
- **Alle Mitglieder wurden über Formulare für die Öffentlichkeit benachrichtigt.** Wurde ein Kontaktformular oder eine öffentliche Umfrage geöffnet, ging an die ganze Wache eine Benachrichtigung über ein neues Formular, die auf eine Seite führte, die sie dann abwies. Nur noch interne Umfragen werden angekündigt.

## v26.18.7

### Verbesserungen

- **Termin und Anwesenheitsliste führen zueinander.** Das Menü am Termin öffnet die Liste für den angezeigten Tag oder legt eine an, wenn es noch keine gibt, und das Menü an der Liste führt zurück zum Termin an genau diesem Tag.
- **Die Anmeldung über ein anderes Gerät fragt nach einer Zahl.** Das Gerät, das hereinmöchte, zeigt eine zweistellige Zahl, und das freischaltende Gerät wählt sie aus sechs aus. Wer nur ein Bild des Codes geschickt bekommen hat, sieht diese Zahl nicht, sodass ein weitergeleiteter Code allein nicht mehr genügt.
- **Das freischaltende Gerät muss nur noch scannen.** Der QR-Code enthält jetzt den Anmeldecode, sodass das Handy direkt das öffnet, was es freischalten soll, statt nach acht Zeichen zu fragen. Der Code steht weiterhin da, falls jemand nicht scannen kann.
- **Neue Einstellungen für gemeinsam genutzte Internetzugänge.** Eine Installation, deren Mitglieder über einen Anschluss ins Internet gehen, kann die Grenzen pro Adresse für die Anmeldung über ein anderes Gerät unter `auth.deviceHandshake` erweitern.

### Sicherheit

- **Ein Anmeldecode gehört jetzt zu genau einem Konto.** Bisher konnte jedes angemeldete Mitglied jeden offenen Code freischalten, sodass ein in einer Gruppe herumgereichter Code das Konto desjenigen preisgab, der antwortete. Du gibst deine Adresse oder deinen Benutzernamen an, bevor der Code entsteht, und nur dieses Konto kann ihn freischalten.

### Fehlerbehebungen

- **Die Anwesenheit ließ sich nur am Tag selbst erfassen.** Der Eintrag dafür erschien am Termin nur, solange der angezeigte Tag der heutige war, sodass eine am Morgen danach nachgetragene oder am Abend vorher vorbereitete Liste gar nicht anzulegen war. Angeboten wird jetzt der Tag, den die Seite zeigt, und die Liste gehört zu diesem Tag.
- **Seltenere Termine tauchten in der Terminübersicht nie auf.** Die Liste sah vier Wochen voraus, sodass ein Termin, der einmal im Quartal oder einmal im Jahr stattfindet, darin vollständig fehlte, obwohl der Kalender daneben denselben Termin zeigte, sobald man vorblätterte. Die Liste sieht jetzt so weit voraus, wie sie für eine volle Seite braucht.
- **Die Anwesenheit eines wiederkehrenden Termins wurde auf das falsche Datum gebucht.** Beim Erfassen der Anwesenheit eines wöchentlichen Termins bekam die Liste das Datum des ersten Termins der Reihe, und an jedem weiteren Tag öffnete sich wieder dieselbe Liste. Jeder Tag bekommt jetzt seine eigene Liste mit dem Datum, das er abdeckt.
- **Bei gemeinsamer Adresse konnte sich immer nur ein Gerät anmelden.** In einem Büro oder Gerätehaus, wo alle über denselben Anschluss ins Internet gehen, wurde das zweite wartende Gerät abgewiesen und wartete dann endlos, ohne zu sagen warum. Jedes Gerät und jedes Konto hat jetzt sein eigenes Kontingent.
- **Eine Bitte, langsamer zu machen, sah aus wie ein allgemeiner Fehler.** Ein Bildschirm, dem gesagt wurde, dass er es zu oft versucht, zeigte dieselbe Meldung wie bei jedem anderen Fehler und riet dazu, einen neuen Code anzufordern, was einen weiteren Versuch verbrauchte. Jetzt steht dort, dass zu oft versucht wurde, und es wird gewartet statt sofort erneut gefragt.
- **Die Anmeldung über ein anderes Gerät war in manchen Browsern versteckt.** Der Link auf der Anmeldeseite erschien nur, wenn der Browser einen Passkey speichern konnte, obwohl diese Art der Anmeldung nie einen brauchte. Er wird jetzt allen angezeigt.

## v26.18.6

### Neue Funktionen

- **Umfrageergebnisse nach Mitgliedern auswerten.** Die Ergebnisse einer internen Umfrage lassen sich nach Mitgliedsart, Gruppen, Tags, Alter und Profilangaben filtern und aufteilen, etwa um die Jugend mit der Einsatzabteilung zu vergleichen oder nur die Antworten der über 40-Jährigen anzusehen. Die Gruppen stehen in eigenen Farben nebeneinander, und die Ansicht lässt sich als Lesezeichen speichern.

### Verbesserungen

- **Umfrage-Exporte zeigen, wer geantwortet hat.** Die Tabelle oder der Ausdruck der Antworten einer internen Umfrage enthält jetzt neben dem Namen auch Mitgliedsart, Gruppen und Alter.
- **Bilder öffnen sich per Klick groß.** Ein Bild oder Galeriebild auf einer Seite oder in einem Artikel aus dem Seiten-Editor und das Foto einer Fundsache öffnen sich über den ganzen Bildschirm, ungeschnitten und mit ihrer Bildunterschrift. Escape oder ein Klick daneben schließt es wieder.
- **Hinweisboxen, Zitate und Bildunterschriften heben sich im PDF aus dem Wiki ab.** Hinweisboxen und Zitate stehen in einem hinterlegten Kasten mit farbigem Balken an der Seite, und die Zeile unter einem Bild steht klein und mittig darunter als seine Bildunterschrift.

### Änderungen

- **Markdown-Dateien im Wiki heißen jetzt Artikel.** Der Eintrag im Menü Neu und der Typ auf einer Kachel lauten „Artikel“ statt „Markdown-Datei“.

### Fehlerbehebungen

- **Bilder fehlten in PDFs aus dem Wiki.** Beim Speichern eines Artikels als PDF fiel jedes Bild weg, und es blieb höchstens sein Alternativtext stehen. Die eigenen Bilder der Wache werden jetzt mitgedruckt, passend zur Seite verkleinert oder in der Breite, die sie bekommen haben.
- **Formatierungen gingen in PDFs aus dem Wiki verloren.** Farbiger Text, Markierungen und Unterstreichungen wurden als einfacher Text gedruckt, und eine Markierung behielt ihre Gleichheitszeichen. Jetzt erscheinen sie im Druck so wie im Artikel.
- **Bildern in Artikeln und Neuigkeiten aus dem Seiten-Editor fehlte ihre hinterlegte Beschreibung.** Sagte der Bildblock selbst nichts, erschienen Alternativtext und Beschreibung, die in der Mediathek am Bild gespeichert sind, weder im Artikel oder in der Neuigkeit noch in Suchtreffer, Vorschau oder PDF. Jetzt erscheinen sie, wie schon auf Seiten.
- **Kacheln wurden auf breiten Bildschirmen sehr groß.** Auf einem großen Monitor blieb es im Wiki bei vier Spalten und im Fundbüro bei drei, sodass sich jede Kachel über einen großen Teil des Bildschirms zog. Die Zahl der Spalten wächst jetzt mit der Breite des Fensters.
- **Fotos im Fundbüro wurden abgeschnitten.** Das Foto einer Fundsache wurde zugeschnitten, um seine Karte zu füllen, und konnte so den Gegenstand selbst verdecken. Jetzt ist das ganze Foto zu sehen, passend verkleinert.

## v26.18.5

### Neue Funktionen

- **Favoriten im Wiki.** Jede Datei und jeder Ordner, auch was eine Partnerwache mit euch teilt, lässt sich mit dem Stern auf der Kachel oder oben in einer geöffneten Datei markieren und findet sich dann im Ordner Favoriten am Anfang des Wikis. Favoriten sieht nur, wer sie gesetzt hat.
- **Das Wiki zeigt, was seine Dateien sind.** Ein Bild oder ein PDF zeigt sich jetzt auf seiner Kachel, das Bild verkleinert und das PDF mit seiner ersten Seite, sodass sich ein Ordner voller Blätter auseinanderhalten lässt, ohne jedes einzeln zu öffnen. Dateien, die schon da waren, bekommen ihr Bild, wenn jemand ihren Ordner das erste Mal öffnet.

### Verbesserungen

- **Dateien im Wiki lassen sich von ihrer Kachel herunterladen.** Eine hochgeladene Datei bietet auf ihrer Kachel einen Knopf zum Herunterladen, so wie ein Eintrag schon sein PDF anbietet, und gibt die Datei genau so heraus, wie sie hochgeladen wurde.
- **Bilder auf Seiten laden in der Größe, in der sie gezeigt werden.** Ein Banner, eine Galerie oder ein Bild auf einer Seite holt jetzt eine für die Seite passende Fassung statt des Fotos, wie es aufgenommen wurde, sodass Seiten schneller öffnen und auf dem Handy weniger Daten brauchen.

### Fehlerbehebungen

- **Ein PDF in der installierten App zu speichern hinterließ ein leeres Fenster.** Unter Android ersetzte das Speichern eines PDFs in Ember, über Firefox auf dem Startbildschirm installiert, die Seite durch eine leere und speicherte nichts, und jede andere Datei meldete einen Fehler, obwohl das Speichern geklappt hatte. Ein PDF öffnet sich jetzt im Betrachter des Browsers, wo es gespeichert werden kann, und eine gespeicherte Datei gilt nicht mehr als gescheitert.
- **Einen Filter im Anwesenheitsbericht zu speichern tat nichts.** Den Filter unter einem Namen zu speichern endete in einer allgemeinen Fehlermeldung, und ein früher gespeicherter Filter konnte ohne seine Mitgliedstypen oder mit nur einer seiner Gruppen zurückkommen. Ein gespeicherter Filter behält jetzt alle Mitgliedstypen und Gruppen, mit denen er gespeichert wurde, und wendet sie auf die aktuelle Woche, den aktuellen Monat, das Quartal oder das Jahr an.

## v26.18.4

### Neue Funktionen

- **Ungespeichertes bleibt euch erhalten.** Was ihr auf einer Seite, in einer Neuigkeit oder in einem Wiki-Eintrag schreibt, bleibt im Browser, wenn ihr die Seite ohne Speichern verlasst, und wird euch beim nächsten Öffnen wieder angeboten. Ein Entwurf wird nach dem Speichern und nach einer Woche vergessen.

### Verbesserungen

- **Dateien öffnen sich auf dem Handy, statt still nicht zu speichern.** Ein Dokument, ein Bild oder eine Aufnahme wird auf Handy und Tablet jetzt in der App selbst geöffnet, mit einem Knopf zum Speichern; eine Werteliste oder ein Archiv geht wie bisher an das Teilen-Menü. Downloads, die so lange brauchten, dass das Teilen-Menü nicht mehr aufging, endeten vorher im Nichts.
- **Exporte heißen nach dem, was in ihnen steht.** Ein Bericht, eine Liste oder eine Anwesenheitsliste kommt als etwas wie `Anwesenheit - Januar 2026.pdf` an statt jedes Mal gleich zu heißen, sodass zwei davon nicht mehr als durchnummerierte Kopien nebeneinander liegen. Der Name folgt der Sprache, in der die Dokumente der Wache geschrieben werden.
- **Tabellen öffnen sich so, wie euer Programm sie erwartet.** Ihr wählt beim Export zwischen Semikolon und Komma, und jede Tabelle trägt jetzt die Kennung, die Umlaute richtig statt als Buchstabensalat öffnet.
- **Die Anwesenheit lässt sich je Quartal auswerten.** Der Bericht bietet das Quartal neben Woche, Monat und Jahr an.
- **Der Anwesenheitsbericht ist auch als Tabelle zu haben.** Die Stunden zu jedem Namen lassen sich als Tabelle exportieren und nicht nur drucken, für alle, die sie anderswo weiterrechnen.
- **Die Antworten eines Formulars lassen sich drucken.** Bisher gab es sie nur als Tabelle.
- **Der Anwesenheitsbericht lässt weg, wer bei nichts war.** Mitglieder ohne Stunden und ohne Termine füllen die Übersicht nicht mehr mit leeren Zeilen, so wie es die Monatstabellen schon vorher gehalten haben.
- **Ein Bild behält, was über es geschrieben wurde.** Wo eine Datei einen Alternativtext oder eine Bildunterschrift trägt, verwendet eine Seite beides, solange die Kachel nichts Eigenes dazu sagt.
- **Listen lassen sich auf dem Handy leichter abarbeiten.** Was mit einer Zeile möglich ist, steht jetzt am Fuß ihrer Karte, jeder Knopf über die volle Breite, statt neben dem Titel eingequetscht. Auch die Spalten auf einer Karte haben mehr Luft zueinander.
- **Der Text eines Termins wird in den Listen richtig dargestellt.** Unter Termine → Kommende und beim Anlegen einer Anwesenheit zeigte eine Beschreibung mit Überschriften, Hervorhebungen oder einer Aufzählung ihre rohen Zeichen, oder sie lief in voller Länge und schob den nächsten Termin vom Bildschirm. Sie wird jetzt so dargestellt, wie sie geschrieben wurde, und nach ein paar Zeilen abgeschnitten, so wie eine Neuigkeit schon vorher.
- **Zwanzig neue Bilder für ein Ausrüstungsstück.** Hose, Stiefel, Turnschuhe, T-Shirt, Pullover, Kappe und Socke kommen zur Kleidung, Axt, Handlampe, Leiter, Pylone, Kanister, Schaufel, Rucksack, Fernglas, Rettungsring, Fahrzeug, Blaulicht, Lagerfeuer und Landkarte zur Ausrüstung. Die bisherigen Notlösungen heißen jetzt schlichter: aus den Fußspuren werden Sohlen, aus der Leiter wird die Poolleiter.

### Änderungen

- **Dokumente werden auf Deutsch geschrieben, solange nicht Englisch verlangt wird.** Eine Wache ohne eingestellte Sprache bekam ihre Berichte und Listen auf Englisch; jetzt bekommt sie sie auf Deutsch. Stellt die Sprache der Wache auf Englisch, um es beim Alten zu belassen.

### Fehlerbehebungen

- **Eine im Baukasten geschriebene Tabelle ging verloren.** Wer im Texteditor eine Tabelle schrieb, speicherte nur die Wörter darin, sodass die Zeilen mit dem Speichern weg waren. Eine Tabelle bleibt jetzt eine Tabelle.
- **Tabellenzellen waren viel breiter als ihr Inhalt.** Eine Tabelle richtete ihre Spalten nach der Zelle mit dem längsten Wort, und das Ziehen an einer Kante arbeitete dagegen. Die Spalten teilen sich die Breite jetzt gleichmäßig, im Editor wie auf der veröffentlichten Seite.
- **Der Speichern-Knopf konnte außer Reichweite rutschen.** Wer genug in den Texteditor schrieb, schob ihn unter den unteren Rand des Fensters. Der Editor übernimmt das Geschriebene jetzt sofort und braucht keinen Knopf mehr.
- **Eine Suche konnte dabei bleiben, dass es nichts zu finden gibt.** Wer in eine Auswahl für Arten, Inventare oder Ausrüstungsbilder tippte, bevor ihre Liste fertig geladen war, sah unter Umständen keine Treffer, auch nachdem alles angekommen war. Jetzt sucht sie erneut, sobald die Liste da ist.
- **Eine Anwesenheitsliste zu einem Termin kam unausgefüllt an.** Wer eine öffnete, fand jeden Namen offen und musste erst am Termin nachsehen, wer zugesagt hatte. Eine Liste kommt jetzt mit allen Zusagen als anwesend an, und wo der Termin eine Anmeldung verlangte, mit allen ohne Zusage als abgemeldet.
- **Wer jemanden von Hand auf eine Liste setzte, konnte ihn als abgemeldet eintragen.** Bei einer Liste zu einem wiederkehrenden Termin wurden die Antworten von heute gelesen statt die für den Abend, um den es geht. Jetzt entscheiden die Antworten für den Tag der Liste.
- **Das Dokument einer Verlustmeldung ließ sich auf dem iPhone nicht sichern.** Der Download, der das Teilen-Menü öffnet, erreichte jeden Knopf außer diesem, sodass die Datei auf einem iPhone oder iPad ungesichert bleiben konnte. Jetzt geht er denselben Weg wie die anderen.
- **Exporte taten auf einem Android-Handy nichts.** Wer dort auf einen Download-Knopf drückte, bekam unter Umständen nur einen leeren Tab und keine Datei, vor allem in einem Browser, der in einer anderen App steckt. Ein Bericht, eine Liste oder eine Anwesenheitsliste öffnet sich jetzt zum Lesen auf dem Bildschirm und lässt sich von dort weiter sichern oder teilen.

## v26.18.3

### Verbesserungen

- **Die Spaltenauswahl einer Tabelle schließt sich von selbst.** Sie blieb offen, bis ihr Knopf noch einmal gedrückt wurde; jetzt schließt sie sich bei einem Klick irgendwo sonst auf der Seite oder mit Escape. Auch das Menü einer Zeile schließt sich, sobald das einer anderen Zeile geöffnet wird.
- **Die Spaltenauswahl blendet alle oder keine auf einmal ein.** Zwei Knöpfe oben darin zeigen oder verbergen alle Spalten, und eine lange Liste verteilt sich auf mehrere Spalten, statt über den Bildschirm hinauszulaufen.
- **Tabellenfilter passen zum Inhalt der Spalte.** Jede Spalte der Mitgliederliste, der Stücke eines Inventars und der Anmeldungen zu einem Termin bietet den Filter an, den ihr Inhalt verlangt: Daten nach Tag, Geburtsdaten zusätzlich nach Alter, Zahlen über einen Bereich und Auswahlfelder über ihre Namen. Sortiert wird nach derselben Regel, sodass Zahlen und Tage in der richtigen Reihenfolge stehen und Auswahlfelder in der, in der sie angelegt wurden.
- **Tabellen merken sich ihre Spalten.** Wo du das Speichern von Komfort-Einstellungen erlaubt hast, sind die für eine Tabelle gewählten Spalten beim nächsten Besuch im selben Browser noch gewählt, und die Mitgliederliste merkt sich die Auswahl für jeden Reiter einzeln. Die Datenschutzerklärung führt das einmal für alle Tabellen auf und fragt deshalb einmalig erneut nach deiner Zustimmung.
- **Tabellen sortieren und filtern auch auf dem Handy.** Auf einem kleinen Bildschirm sind die Zeilen Karten mit den gewählten Spalten, darüber stehen eine Sortierung und ein Filter.
- **Weitere Listen der Wache sortieren und filtern nach jeder Spalte.** Die Warteschlange der Bewegungen, geliehene Ausrüstung, Inventarprüfungen, die Inventarübersicht, die Mitgliederliste im Inventar, Wartelisten, die Anmeldestatistik, ehemalige Mitglieder, der Stand der Zwei-Faktor-Anmeldung, die Nutzung der Kalender-Feeds sowie Backlog und Archiv der Boards funktionieren wie die Mitgliederliste: Jede Spaltenüberschrift sortiert und filtert, und bei den längeren lassen sich die Spalten wählen.
- **Die Listen des Verbands und der Administration ziehen nach.** Die Mitgliederliste des Verbands, der Speicher, die Bewegungen und die Ausrüstung auf den Wachen sowie in der Administration die Bewerbungen, das Zwei-Faktor-Protokoll, der API-Status, die Datenverfolgung, das Mail-Protokoll und die Beacon-Zahlen sortieren und filtern über jede Spaltenüberschrift und lassen ihre Spalten wählen.
- **Bewerbungen mit unbestätigter Adresse sagen das.** Eine Bewerbung, deren Adresse noch nicht bestätigt ist, erscheint nicht mehr als wartend wie die anderen, sodass sich beide unterscheiden und filtern lassen.
- **Die Beacon-Zahlen zeigen Konten und Wachen.** Zwei Spalten, die erfasst, aber nie angezeigt wurden, lassen sich in der Spaltenauswahl einschalten.

### Änderungen

- **Sortieren und Filtern sind in die Spaltenüberschriften gewandert.** Die Sortierliste und die Filterknöpfe der Bewegungen, die Sortierknöpfe der geliehenen Ausrüstung und der Sortierschalter der Inventarprüfungen sind weg; stattdessen sortieren und filtern die Spaltenüberschriften, und die Bewegungen filtern ihre Stücke nach Inventar und ihre Schritt-Spalte nach Status, nach wem dran ist und nach dem erreichten Schritt beim Namen. Die Mitgliederliste im Inventar vergisst einmalig die vor dieser Version gewählten Spalten.

### Fehlerbehebungen

- **Nach einem Datum sortierte Anmeldungen standen durcheinander.** In der Tabelle der Anmeldungen zu einem Termin sortierte eine Datumsspalte die Tage als Text, sodass der 2. Januar vor dem 15. Dezember des Vorjahres stand. Sie sortiert jetzt nach dem Tag.
- **Ein gespeicherter Mitgliederfilter vergaß die offenen Fragen.** Ein gespeicherter Filter nach Personen, die eine Frage nicht beantwortet hatten, kam beim erneuten Auswählen ohne diese Bedingung zurück. Jetzt kommt er vollständig zurück.
- **Gruppiertes Inventar ignorierte die Tabellensteuerung.** Wo die Stücke eines Inventars nach Art gruppiert sind, hatten Spaltenauswahl sowie Sortieren und Filtern über eine Spaltenüberschrift keine Wirkung. Jetzt gelten sie für jede Gruppe.
- **Erziehungsberechtigte konnten die Dateien eines Termins nicht öffnen.** Bei einem Termin, der nur bestimmten Mitgliedern angezeigt wird, sahen Erziehungsberechtigte ihn über ihre Kinder, bekamen seine Dateien aber verweigert. Die Dateien stehen ihnen jetzt offen, sobald eines ihrer Kinder den Termin sehen darf.
- **Downloads taten auf dem iPhone nichts.** Ein Druck auf einen Download-Knopf auf iPhone oder iPad konnte ohne jede Meldung ins Leere gehen, vor allem im Browser, der in andere Apps eingebaut ist. Die Datei öffnet jetzt das Teilen-Menü, von wo aus sie sich in Dateien sichern oder weitergeben lässt.

## v26.18.2

### Neue Funktionen

- **Eine Personenliste lässt sich mit selbst gewählten Spalten anzeigen.** Wer zu einem Termin kommt, steht jetzt mit dem daneben, was die Wache wissen will, die Mitgliederliste bietet dieselbe Tabelle, und eine Spaltenauswahl lässt sich unter einem Namen speichern und als Blatt zum Mitnehmen oder als Tabelle für den Schreibtisch herausgeben. Angeboten und aufgeschrieben wird nur, was du auch sehen darfst; eine Frage, die du nicht lesen darfst, fehlt ganz, statt leer dazustehen.

### Fehlerbehebungen

- **Ein jährlicher Termin konnte am falschen Tag auftauchen.** Bei einer Wache, deren Uhr der des Servers vorausgeht, zählte ein um Mitternacht beginnender Abend als der Tag davor, sodass der Jahrestag eines jährlichen Termins einen Tag zu früh fiel. Der Tag wird jetzt auf der Uhr der Wache gelesen.
- **Die Anmeldung konnte einen Tag zu früh schließen.** Die Prüfung, die eine Anmeldung eine bestimmte Zahl von Tagen vor dem Termin schließt, fragte den Server nach dem Datum statt die Wache, sodass eine Wache, die vorausgeht, in den letzten Stunden des Abends noch beim Vortag war und ihre Listen einen Tag daneben schloss.

## v26.18.1

### Neue Funktionen

- **Eine Partnerwache kann eigene Plätze bekommen.** Ein mit einer anderen Wache geteilter Termin kann Plätze für sie zurücklegen, mit oder ohne Obergrenze, und diese Wache wählt dann selbst, wer von ihren Leuten sie einnimmt, statt auf eine Bestätigung zu warten. Ist nichts zurückgelegt, bestätigt die ausrichtende Wache wie bisher jeden Gast selbst.
- **Eine Station bestimmt, wann ihre Benachrichtigungen verschickt werden.** Unter Station → Mailing nennt sie die Uhrzeiten, zu denen die gesammelten Benachrichtigungen rausgehen, etwa sieben Uhr morgens und zwei Uhr nachmittags, oder einfach stündlich. Was dazwischen ankommt, wartet auf den nächsten Termin: Eine Station, die eine Mail am Tag will, bekommt jetzt eine Mail am Tag.

### Verbesserungen

- **Eine Abmeldung von einem Termin lässt sich zurücknehmen.** Fünf Minuten lang lässt sich die Abmeldung über die eingeblendete Meldung wieder zurücknehmen, und zurück kommt der Platz, der belegt war, und nicht eine neue Anmeldung am Ende der Warteschlange. Die letzten beiden Knöpfe, die einen Platz auf einen Druck hin zurückgaben, der für einen ganzen Haushalt und der am Termin einer Partnerwache, fragen jetzt vorher nach, wie die übrigen es längst tun.
- **Zu spät zur Anmeldung sagt jetzt, wer weiterhelfen kann.** Eine erneute Anmeldung nach dem Anmeldeschluss endete in einer nichtssagenden Fehlermeldung. Jetzt steht dort, dass die Anmeldung geschlossen ist und dass die Terminleitung noch jemanden aufnehmen kann.
- **Ein Gast einer Partnerwache wird behandelt wie ein eigenes Mitglied.** Seine Anmeldung wird sofort angenommen, wenn der Termin keine Bestätigung verlangt, statt auf eine zu warten, um die nie jemand gebeten wurde, und sie wird abgelehnt, wenn der Termin keine Anmeldungen annimmt, abgesagt wurde oder die Anmeldung geschlossen ist. Eine Abmeldung bleibt vermerkt, damit die ausrichtende Wache erkennt, wer sich abgemeldet hat und wer nie geantwortet hat.
- **Drei weitere Bilder für ein Ausrüstungsstück.** Kopfhörer, Schlüssel und Tacker stehen jetzt zusätzlich zur Auswahl, unter Ausrüstung und Allgemein.
- **Wer einem Verbund folgt, erfährt von dessen Partnerwachen.** Benachrichtigungen aus einem Verbund wurden zwar gesammelt, aber an niemanden verschickt: Wer einem Verbund folgte, um über die Partner auf dem Laufenden zu bleiben, hörte gar nichts. Sie gehen jetzt mit denselben Zeiten und Einstellungen raus wie die einer Station.
- **Die Dateien eines Termins werden gezeigt, nicht nur angeboten.** Ein Druck darauf öffnet die Datei an Ort und Stelle: Herauszufinden, welches von vier Blättern die Karte ist, heißt nicht mehr, alle vier herunterzuladen. Das Speichern bleibt eine eigene Schaltfläche.
- **Dateien zeigen, was in ihnen steckt.** Bilder und die erste Seite eines PDFs stehen jetzt neben der Datei, in der Liste eines Termins wie in der Mediathek, statt einer Reihe gleicher Symbole.
- **Auswahlmöglichkeiten an Terminen und Wartelisten werden zeilenweise erfasst.** Beide fragten die ganze Liste noch in einem einzigen Feld ab, das eine trennte bei Zeilenumbrüchen, das andere bei Kommas: Eine Auswahl mit Komma wurde so unbemerkt zu zweien. Sie nutzen jetzt denselben Editor wie überall sonst, mit einer Zeile je Auswahl, die sich umsortieren lässt.
- **Die Löschen-Schaltfläche an den Feldern eines Termins sitzt an einer festen Stelle.** Sie teilte sich eine Zeile, die umbrach, und konnte dadurch mitten im Bereich zwischen anderen Einstellungen landen; jetzt steht sie oben rechts an ihrem Feld.
- **Die Neuigkeitenliste liest sich wieder als Liste.** Ein langer Beitrag füllt nicht mehr die ganze Seite: Beiträge werden auf wenige Zeilen gekürzt und laden zum Weiterlesen ein, den Rest gibt es auf der Seite des Beitrags.

### Änderungen

- **Benachrichtigungsmails gehen frühestens stündlich raus.** War eine Instanz auf eine kürzere Sammelzeit als eine Stunde eingestellt, werden ihre Stationen jetzt zur vollen Stunde angeschrieben. Wer sich auf eine kürzere Sammelzeit verlassen hat, sollte wissen, dass sie die Wartezeit nicht mehr darunter drückt.

### Fehlerbehebungen

- **Neuigkeiten von den Machern von Ember trugen in der Liste kein Zeichen.** Das Ember-Logo erschien erst im geöffneten Beitrag, nicht in der Liste, aus der er geöffnet wurde: Dort war ein solcher Beitrag von einem an der Station geschriebenen nicht zu unterscheiden.
- **Das Löschen eines Kontos meldete Probleme, die keine waren.** Beim Entfernen eines Kontos wurden mehrere Datenarten aufgeführt, die nicht aufgeräumt werden konnten, obwohl die Datenbank sie längst entfernt hatte und nichts zurückblieb. Die Liste des Aufzuräumenden wird jetzt gegen die Datenbank selbst geprüft und kann nicht mehr unbemerkt auseinanderlaufen.
- **Wer seinen Platz zurückgab, konnte ganz aus der Liste verschwinden.** Ein noch nicht bestätigter Platz wurde beim Zurückgeben gelöscht: Die Anmeldeliste war dann einfach um einen Eintrag kürzer und nichts sagte, wer abgesprungen war, obwohl die Benachrichtigung darüber verschickt wurde. Jeder zurückgegebene Platz bleibt jetzt als zurückgezogen in der Liste, und eine erneute Anmeldung funktioniert wie zuvor.
- **Eine am späten Abend geöffnete Liste galt dem Vortag.** Wurde eine Anwesenheit aus einem wiederkehrenden Termin gestartet, las sie das Datum von der Uhr des Servers statt von der der Station: In den letzten Stunden vor Mitternacht wurde die Liste damit für den vorherigen Termin geöffnet und trug dessen Zeiten. Der Tag richtet sich jetzt durchgehend nach der Station.

## v26.18.0

### Neue Funktionen

- **Eine Problemmeldung kann ein Bild der Seite mitbringen.** Auf Knopfdruck fragt der Browser, was geteilt werden soll, und bietet diesen Tab zuerst an, sodass kein Dialog des Betriebssystems nötig ist; oder du wählst ein Bild, das du selbst gemacht hast. Zieh über alles, was niemand sehen soll, und es wird übermalt, bevor die Meldung rausgeht. Der Dialog tritt während der Aufnahme zur Seite, damit die Seite im Bild ist und nicht der Dialog. Von allein wird nie etwas aufgenommen, Passwortfelder sind abgedeckt, bevor das Bild überhaupt erscheint, und eine Meldung ohne Bild ist wie bisher.
- **Ein Mitglied kann so genannt werden, wie es alle tatsächlich nennen.** Wer im Register Maximilian heißt und in der ganzen Wache Max gerufen wird, hinterlegt einen Spitznamen im Profil, und von da an steht auf dem Brett, in den Kommentaren, bei den Anmeldungen, in den Benachrichtigungen und in den Mails Max. In Mitgliederlisten steht `Maximilian "Max" Hoffmann`, damit niemand raten muss, wer gemeint ist. Das Mitglied setzt seinen eigenen im Profil, wer sich um es kümmert, darf einen für es setzen, und wer die Mitglieder der Wache pflegt, darf einen im Profil des Mitglieds in der Verwaltung richtigstellen. Sonst niemand, und wer ihn geschrieben hat, wird in jedem Fall festgehalten. Eine Wache, die lieber durchgehend Registernamen führt, schaltet das Ganze ab, und jeder hinterlegte Spitzname bleibt erhalten.
- **Auf einem Dokument steht weiterhin der Name aus dem Register.** Anwesenheitsliste, Prüfprotokoll, Bestands- und Bewegungsexporte und die Datenauskunft nennen Maximilian Hoffmann, was immer die Bildschirme sagen. Wer die Wache verlässt, behält in den alten Einträgen den Namen, unter dem die Wache ihn kannte.
- **Eine Anwesenheit kann ohne passende Vorlage begonnen werden.** Neben den Vorlagen steht jetzt eine Leere Anwesenheit, die in einem zweiten Schritt fragt, welche Mitgliedstypen und welche Gruppen eingetragen werden, und danach die gewohnte vorausgefüllte Liste öffnet. Beides ergänzt sich, und eine Wache muss dafür keine leere Vorlage mehr aufbewahren.

### Verbesserungen

- **Eine Vorlage sagt vor der Auswahl, was sie mitbringt.** Jede Kachel auf der Seite für eine neue Anwesenheit nennt jetzt die Gruppen, die sie einträgt, und die Felder, die sie abfragt; die Wahl läuft damit nicht mehr über das Gedächtnis. Eine Vorlage, die niemanden einträgt, sagt auch das.
- **Das Änderungsprotokoll sagt, wann eine Version erschienen ist.** Jeder Eintrag trägt jetzt den Tag seines Erscheinens, mit der genauen Uhrzeit unter dem Mauszeiger, und endet mit einem Link, der seine Änderungen gegenüber der vorherigen Veröffentlichung auf GitHub öffnet.
- **Ein Geburtsdatum kann ohne das Alter dahinter stehen.** Das Feld hat jetzt einen Schalter dafür, eingeschaltet wie bisher, damit eine Wache, die das Alter zusätzlich als eigene Frage stellt, es nicht zweimal in einer Zeile stehen hat.
- **Ein berechnetes Feld bietet nur noch die Einstellungen an, die es erreichen.** Seine Antwort schreibt niemand, also fragt es nicht mehr, ob eine Antwort erwartet wird, ob sie geschrieben werden darf, ob eine Änderung gemeldet werden soll oder womit sie beginnen soll.
- **Eine Namensliste bleibt eine Namensliste.** Was bei jemandem offen ist, steht nicht mehr unter jeder Zeile aufgeklappt. Eine Zeile sagt, wie viele Vorgänge es sind, ein Geburtstag steht weiterhin daneben, und ein Druck öffnet alles. Eine Wache mit vierzig Leuten und je einem Tausch hatte aus der Anwesenheitsliste eine Seite voller Besorgungen gemacht.
- **Ein Tausch kann abgebrochen werden, während das Mitglied davorsteht.** Wer die Kontrolle führt, kann ihn von der Liste aus löschen; es wird vorher gefragt und das Teil genannt. Dort stehen nur Tausche, bei denen noch nichts übergeben wurde, es gibt also nie etwas zurückzunehmen.
- **Das Bild einer Meldung kann an einen Beacon weitergehen, nachdem jemand hier es angesehen hat.** Eine Meldung mit Bild wartet in der Verwaltungsliste, bis sie weitergegeben wird; dort lässt sich vorher mehr übermalen oder das Bild aus der Sendung nehmen. Ein Schalter in den Beacon-Einstellungen schickt sie stattdessen sofort raus, und ein weggelassenes Bild wird einer Meldung nie nachgereicht.
- **Problemmeldungen werden aufgeräumt.** Dreißig Tage nachdem eine Meldung als erledigt markiert wurde, wird sie mit ihrem Bild gelöscht. Bisher blieben sie für immer liegen.

### Fehlerbehebungen

- **Ein Foto auszuwählen ließ die Seite stehen.** Beim Auswählen eines Profilbilds reagierte die ganze Seite nicht mehr, während das Bild auf eine sendbare Größe gebracht wurde, ohne dass etwas davon zu sehen war, und zwar lange genug, dass Leute noch einmal drückten und fragten, ob es geklappt hat. Die Wartemarkierung erscheint jetzt vor der Arbeit, und die Arbeit selbst geht an einen anderen Thread, wo der Browser einen hat.
- **Es wurde eine Profiländerung gemeldet, die niemand gemacht hat.** Ein Profil zu öffnen und zu speichern zählte jede unbeantwortete Frage, die unbeantwortet blieb, als Änderung, weil eine nie beantwortete Frage und eine mit leerem Feld beantwortete unterschiedlich gespeichert und als verschieden gelesen wurden. Ein Alter, das sich aus einem Geburtsdatum selbst errechnet, wurde genauso gemeldet, obwohl es niemand schreiben kann. Beides wird nicht mehr aufgezeichnet und niemandem mehr zur Bestätigung vorgelegt.
- **Wer für ein Mitglied verantwortlich ist, kam nicht an dessen Dokumente.** Die Einverständniserklärung, der ärztliche Vermerk und alles andere, was die Wache für ein Kind aufbewahrt, wurde genau der Person verweigert, die es unterschreibt, und es gab auch keinen Bildschirm dafür. Sie stehen jetzt im Profil unter den eigenen Dokumenten, zum Lesen und nicht zum Hinzufügen, und was vor dem Mitglied verborgen ist, ist auch vor ihnen verborgen.
- **Jemand konnte einen Tag vor dem Geburtstag ein Jahr älter werden.** Auf einem Gerät mit einer Zeitzone hinter UTC lagen das Alter hinter dem Geburtsdatum und das Alter in einer eigenen Spalte beide einen Tag vor sich selbst. Ein Geburtsdatum wird jetzt als der Tag gelesen, den es nennt, egal wo der Lesende sitzt.
- **Ein aus einem Datum berechnetes Alter konnte eine alte Zahl zeigen.** Das Profil eines Mitglieds und das Formular, auf dem seine Antworten gegeben werden, zeigten, was einmal in das Feld geschrieben worden war, statt der Zahl, die sich ergibt, und das änderte sich nie wieder. Es wird jetzt überall berechnet, wo es steht, und angezeigt, ohne zum Überschreiben angeboten zu werden.
- **Ein Mitglied wurde beim Öffnen des eigenen Vorgangs vier Mal abgewiesen.** Die Seite bot das Formular zur Wahl des Ersatzteils allen an, die den Vorgang sehen konnten, und dieses Formular fragt dafür das gesamte Inventar und alle Mitglieder der Wache ab. Das Ersatzteil wird jetzt nur noch dort angeboten, wo das Lager auch gelesen werden darf; sonst steht eine Zeile, dass die Wache es einträgt.
- **Ein Mitglied konnte einen Schritt abbrechen, der ihm nicht gehörte.** Jeder offene Vorgang bot die Schaltfläche zum Ablehnen allen an, die ihn ansahen, gleich auf welche Partei der Schritt wartete. Der Bereich wird jetzt nur noch der Partei gezeigt, die an der Reihe ist, und wem das Übergehen erlaubt ist.
- **Ein Termin am späten Abend zeigte keine seiner Anmeldungen.** Die Seite ermittelte den Tag des Termins nach der Uhr des Lesers, während alles, was zu ihm gehört, nach der Uhr der Station abgelegt wird: ein Termin, der in der Zeitzone des Lesers nach Mitternacht endet, oder aus einem anderen Land als dem der Station betrachtet, zeigte deshalb eine leere Anmeldeliste, aus der sich weder Checkliste noch Umfrage starten ließ. Der Tag wird jetzt durchgehend nach der Uhr der Station gelesen.
- **Das Umbenennen eines Datums leerte jedes daraus berechnete Alter.** Ein Altersfeld hielt sich am Namen der Frage fest, aus der es zählt, sodass eine Umbenennung die Spalte leer zurückließ, ohne zu sagen warum. Es hält sich jetzt an der Frage selbst fest, und bestehende Altersfelder werden übernommen, wie sie sind.

### Änderungen

- **Eine Person wird auf eine Art geschrieben.** Ember hat an etwa hundertsechzig Stellen selbst entschieden, wie ein Name zu schreiben ist, weshalb eine Liste und eine Auswahl sich über dasselbe Mitglied uneinig sein konnten. Jetzt gibt es eine Stelle, die die Frage beantwortet, und eine Art zu fragen, in Java wie in der Datenbank, und einen Test, der beide auf dieselbe Antwort festnagelt.

## v26.17.3

### Fehlerbehebungen

- **Ein Termin wurde in der Uhr des Servers geschrieben statt in der der Wache.** Ein Abend von 09:00 bis 14:00 kam im Benachrichtigungs-Feed als 07:00 bis 12:00 an, weil die Maschine, die den Feed baut, UTC führt und die Zeitzone der Wache nie gefragt wurde. Zeiten stehen jetzt dort, wo der Termin stattfindet, und eine Wache ohne eingetragene Zeitzone liest weiterhin in UTC. Auch die Zeit in einem exportierten Selbstcheck folgt der Wache, und eine Kalenderdatei einer Wache mit unlesbarer Zeitzone fällt nicht mehr auf die des Servers zurück.
- **Die Erinnerung an einen Termin kurz nach Mitternacht kam einen Tag zu früh.** Auf welchen Tag ein Termin fällt und welcher Tag gerade ist, wurden beide in der Uhr des Servers bestimmt, sodass halb eins in der Wache als der Abend davor zählte und jede Erinnerung dafür einen Tag danebenlag.

## v26.17.2

### Verbesserungen

- **Ein Beacon erfährt jetzt, was ein Fehler überhaupt war.** Ein Fehler kam als Logger-Name, Stufe und Anzahl an, und bei einer Warnung ohne Exception ist das alles, was es gibt, sodass mehrere verschiedene Fehlschläge derselben Klasse als eine Zeile ankamen, die keinen davon benannte. Was dabei geloggt wurde, reist jetzt mit, ohne Mailadressen.
- **Eine weitergegebene Meldung kommt mit dem Bildschirm an, über den sie geschrieben wurde.** Browser, Fenstergröße, die Rechte der schreibenden Person und die letzten Anfragen der Seite reisen mit, jede Adresse ohne ihre Parameter, so wie die Seite selbst schon vorher. Wer sie geschrieben hat, bleibt weiterhin in der Wache. „Der Knopf tut nichts" benennt für sich genommen keinen Fehler.

### Fehlerbehebungen

- **Ein Link auf eine andere Seite dieser Instanz war kein Link.** Alles, was als Pfad geschrieben ist, und so ist alles innerhalb von Ember geschrieben, verlor auf dem Weg zur Anzeige seine Adresse und kam als unterstrichener Text an, dem niemand folgen konnte. Der Link in dem Eintrag, den Ember nach einer Aktualisierung schreibt, war einer davon. Links auf andere Seiten waren nie betroffen.
- **Ein Systemeintrag bot einer Wache drei Schaltflächen, die nicht funktionieren konnten.** Bearbeiten, löschen und nachsehen, wer ihn gelesen hat, sind Rechte einer Wache an ihren eigenen Einträgen, und ein Eintrag der Instanz gehört zu keiner Wache, also antwortete jede davon mit „nicht gefunden". Sie werden nicht mehr angeboten, und ein solcher Eintrag trägt jetzt das Ember-Logo statt der Initialen eines Namens, den niemand hat.
- **Eine Benachrichtigung schrieb das Datum so, wie eine Datenbank es schreibt.** Die Erinnerung an einen Termin nannte als Tag 2026-09-19 statt 19.09.2026, ebenso jede andere Benachrichtigung mit einem Tag darin: neue Termine, eine noch fehlende Antwort, ein zurückzugebender Selbstcheck.

## v26.17.1

### Fehlerbehebungen

- **An ein Beacon gemeldet kam nie etwas an.** Jeder Fehler und jede Meldung wurde vor dem Speichern als unsigniert abgewiesen, weil eine Zustellung den Schlüssel nicht mitbrachte, an dem ihre Signatur geprüft wird. Die Abweisung stand auch in keinem Log, sodass Betreiber ein Beacon mit Zahlen darauf und sonst nichts sahen, selbst auf einer Instanz, die an sich selbst meldet. Zustellungen bringen den Schlüssel jetzt mit, und ein Beacon, das eine abweist oder nicht erreichbar ist, steht im Log.
- **Eine Meldung ließ sich nicht von Hand weitergeben.** Meldungen erreichten ein Beacon nur beim Schreiben, alles vor dem Einschalten des Schalters blieb also liegen, ohne Möglichkeit es zu senden. Die Liste bietet jetzt, was das Fehlerprotokoll schon immer bietet: erst sehen, was genau hinausgeht, dann senden.

## v26.17.0

### Neue Funktionen

- **Ein Termin kann Dateien mitgeben.** Der Laufzettel, das Formular zum Mitbringen oder der Plan für den Abend wird aus der Mediathek gewählt oder dort hochgeladen und steht auf der Terminseite zum Herunterladen bereit. Jede Datei ist entweder für alle da, die den Termin sehen dürfen, Partnerwachen eingeschlossen, oder bleibt bei denen, die den Termin durchführen.
- **Das Änderungsprotokoll steht auf Deutsch und kommt mit der Instanz.** Die Seite holt die Einträge nicht mehr aus dem Browser heraus bei GitHub, sondern von der eigenen Instanz. Sie bleibt damit auch ohne Verbindung nach außen lesbar, und niemand muss dafür eine Adresse bei GitHub hinterlassen.
- **Nach einer Aktualisierung steht in den Neuigkeiten, was sich geändert hat.** Wurde die Instanz auf eine neue Version gehoben, schreibt Ember einmalig einen Eintrag für die Verwaltung, mit den Änderungen genau dieser Version und einem Link auf das vollständige Änderungsprotokoll.

### Änderungen

- **Ein neues Recht für die internen Daten eines Termins.** Es öffnet das benötigte Material und die Dateien, die der Termin zurückhält, ohne etwas ändern zu dürfen. Wer Termine bearbeiten darf, hat es bereits, es muss also nichts neu vergeben werden; gib es den Leuten, die Abende durchführen, aber kein Inventar führen.
- **Eine Profilfrage wird einmal geschrieben und denen gestellt, die sie beantworten sollen.** Mitglieder → Konfiguration hat keinen Reiter je Mitgliedsart mehr: auf der einen Seite stehen die Fragen, jede einmal geschrieben, und daneben steht zur gewählten Frage, wer sie gestellt bekommt, beliebig viele Mitgliedsarten und beliebig viele Gruppen, auf demselben Bildschirm, den ein Verband für seine eigenen Fragen nutzt. Ob eine Antwort erwartet wird, wie breit das Feld gezeichnet wird und ob diese Zielgruppe hineinschreiben darf, kann sich je Zielgruppe unterscheiden, und die Reihenfolge jedes Formulars gehört diesem Formular.
- **Eine neue Frage wird niemandem gestellt, bis du sagst, wem.** Sie ist aufgeschrieben und erreicht kein Profil, solange keine Zielgruppe genannt ist, was die Liste an der Zeile sagt, statt es bemerkt werden zu lassen. Anwärter sind jetzt eine eigene Art, eine Wache kann sie also weniger fragen als ein Mitglied.
- **Ein Formular wird dort angeordnet, wo es gelesen wird.** Die Vorschau neben den Fragen ist das Formular selbst: zieh ein Feld dorthin, wo es hingehört, zieh an seiner rechten Kante, um seine Breite zu setzen, und setz einen Abstand hinein, der das Nachfolgende weiterschiebt, damit zwei Fragen unter zwei anderen stehen.
- **Mehrere Fragen lassen sich in einem Zug an eine Zielgruppe stellen.** Hak sie in der Liste an, wähl eine Mitgliedsart oder eine Gruppe, und jede einzelne davon wird dieser Zielgruppe auf einmal gestellt.

### Fehlerbehebungen

- **Dieselbe Frage konnte zweimal auf einem Profil stehen.** Hatte eine Wache dieselbe Frage einmal für die eine und einmal für die andere Mitgliedsart aufgeschrieben, begegnete sie jemandem, der als beides zählt, zweimal, und die beiden Fassungen sammelten verschiedene Antworten auf das, was sich als eine Frage liest. Fragen gleichen Namens und gleicher Art werden bei der Aktualisierung zu einer zusammengeführt, wobei die ausgefüllte Antwort erhalten bleibt, wenn nur eine der beiden eine hatte; der Stand der Fragen und ihrer Antworten von vor der Zusammenführung wird zuvor in eine Datei im Datenverzeichnis geschrieben.
- **Problemmeldungen wurden nie an ein Leuchtfeuer weitergegeben.** Das Einschalten von "Problemmeldungen automatisch weitergeben" merkte sich die Wahl und änderte nichts: eine geschriebene Meldung lag auf der Instanz und ging nicht weiter, ein Leuchtfeuer sammelte also Fehler und Zahlen, aber kein einziges Wort von jemandem. Meldungen werden jetzt weitergegeben, sobald sie geschrieben sind, und die Abfrage in der Adresse der Seite bleibt zurück.
- **Ein Leuchtfeuer wies alles ab, was ihm gemeldet wurde.** Meldete eine Instanz nicht zufällig an sich selbst, wurde jede unterschriebene Sendung als an ein anderes Leuchtfeuer gerichtet abgewiesen, der Betrieb sah also ein leeres Leuchtfeuer ohne Hinweis darauf, warum. Ein Leuchtfeuer wägt eine Sendung jetzt gegen die eigene Adresse ab, und das ist die aus `api.baseUrl`.
- **Was einem Termin fehlt, bot eine Schaltfläche an, die den Drückenden abwies.** Das benötigte Material beim Verband anzufragen wird jetzt nur noch denen angeboten, die überhaupt Material anfragen dürfen; alle anderen sehen weiterhin, was fehlt.
- **Ein später ausgefüllter Bogen trug unter den vergangenen das falsche Datum.** Ein Abend, der Tage oder Wochen später eingetragen wurde, stand unter dem Datum der Eingabe statt unter dem des Abends und sortierte sich zwischen die Bögen jener Woche, sodass ein Abend im Juli ganz oben mit September stand. Vergangene Bögen tragen jetzt ihr eigenes Datum und laufen vom jüngsten Abend abwärts.
