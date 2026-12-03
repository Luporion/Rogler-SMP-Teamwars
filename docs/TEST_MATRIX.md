# Testmatrix – aktueller Stand v0.9.2

Stand: 12. November 2026.

## v0.9.2 Core-Tickets und Teamfunk

| Prüfung | Abnahme |
|---|---|
| Core-Quote, Offline-Regel und manuelle FTB-Tickets | Quote mit platzierter Basis prüfen, Team abmelden, Core packen und denselben Weltstand neu starten. Manuelle FTB-Markierung bleibt beim Freigeben der Core-Tickets erhalten. |
| Funk mit mehreren Clients | Zwei FTB-Teams, getrennte Dimensionen, normaler Näherungschat, Funk, Teamwechsel, Zuhörer stumm schalten und Rejoin. |
| Last auf dem vollständigen Modpack | Baseline und zusätzliche Core-Tickets bei gleicher Spielerzahl und Maschinenlast vergleichen. Create Power Loader und Compact Machines separat prüfen. |

## v0.9.0 Kartenabgleich

| Prüfung | Status |
|---|---|
| Eigener Kartenstatus, Abweisung fremder Teamziele, begrenzte Reportseiten | Service-Regressionslauf |
| Core-Kompilierung für Minecraft 1.21.1 / NeoForge 21.1.249 | Lokaler Gradle-Build |
| Dedicated-Server mit FTB und ohne XMMP | Start und leerer Erkundungsstatus für neue Spieler-ID erfolgreich |
| XMMP-Verbindung, Versionshinweis und Einstellungsmenü im Client | Zwei verbundene DEV-Clients ausstehend |
| Teamwechsel, Dimension, Rejoin und Neustart in beiden Karten | Mehrspielerprüfung ausstehend. Bereits im nativen Cache gespeicherte fremde Kacheln können sichtbar bleiben. |
| Vergleich der Serverlast mit gleicher Spielerzahl und demselben Kartendatenstand | Ausstehend |

## v0.8.9 Teamverwaltung

| Prüfung | Ergebnis |
|---|---|
| Rollen, Zielrollen, Anfragegrenzen und Fremdteam-Bericht | Java-Regressionssuite einschließlich TeamManagementPolicyTests |
| Bestehende Konfig ohne Aktivierung, Opt-in | TeamWarsSettingsTests |
| Native FTB-Erstellung, Einladung und Beitritt am Limit | Lokaler NeoForge Dedicated Server, FTB Teams 2101.1.11 |
| Persistenz und Bestand nach Senkung der Mitgliedergrenze | Lokaler Server-Neustart mit derselben Testwelt |
| Sichtbarkeit und Bedienung mit zwei verbundenen Clients, XMMP und Live-Modpack | Offen |


## Bereits bestätigte Basis

| Bereich | Evidenz | Status |
|---|---|---|
| v0.8.7 Build/Installation/Start | Terminal und Serverdiagnose für Commit e22eecb9 | Erfolgreich |
| Claims und Chunkloading-Markierungen auf beiden Karten | Nutzerbestätigung 10.11. | Erledigt |
| Weitere vorhandene Funktionen | Nutzer: weitere Tests grundsätzlich erfolgreich | Alltagsfunktion bestätigt; kein Einzelprotokoll jedes Randfalls |
| Leerlauf nach Startphase | JFR, ungefähr 1,8 ms mittlere Tickzeit | Baseline; kein Vergleich unter Spielerlast |

## v0.8.8-Prüfungen

| Prüfung | Automatisierte Abdeckung | Minecraft-Abnahme |
|---|---|---|
| Own-Team-Scope / manipuliertes Ziel | DiagnosticPolicyTests; echte Service-Tests mit Teamwechsel und Widerruf zwischen Scope-Lesen und Versand | Nicht-OP: eigene Seite; Teamwechsel; manipulierte claims/action-Anfrage verweigert |
| OP2/OP4-Diagnose | Bestehende Admin-Policy, neue Report-Grenzen | OP2 sieht ausgewähltes Team; verliert nach Entzug der Rechte den Berichtszugriff |
| Read-only FTB-Adapter | Echter Reader gegen FTB-Vertragsdouble mit Mutationsfallen; fremde Details, fehlende API, harte Scanlimits | Welt ohne neue Claims/Tickets/Dateireparaturen durch reine Abfrage |
| Markiert vs. FTB-Regel vs. geladen | Adaptertest mit markiert=true, API=false, geladen=true | Vergleich mit FTB-Markierung; entladene Corezone wird durch Status nicht geladen |
| Teamgesamtzahlen/Quoten | Kleines Dateninventar, negative/unbekannte Limits, >512 Claims ohne Iteration | Mit aktuellen FTB-Teamlimits vergleichen; bei großer Claimmenge eindeutig unbekannt |
| Berichtsseiten | Grenzen/Seitenmodell; bounded UTF-Felder | Kleine und große GUI-Skala, vor/zurück, Tooltip, Resize, erneutes Aktualisieren |
| Eigener Resync | Frischer Team-Scope, vorhandene Daten, Cooldown; bestehender Admin-Sync bleibt | Normales Teammitglied erhält nur seine vorhandenen Claims; keine neue Claim-Reparatur |
| Admin-Befehlsdetails | Bestehende Allowlist; echter Service/Codec gegen Stubs; lange Ausgabe, Paging und Logout getestet | diagnostics/coreaudit/claimaudit mit tatsächlichen Textdetails statt nur Code |
| Protokoll/Metadaten | Protokoll-4-Guard; Gradle/Modkonstante/TOML-Abgleich | Server und Clients gemeinsam 0.8.8; Start/Join ohne Payloadfehler |
| Bestehende Regressionen | Gesamte Core-Serie, Timer, inkrementelle Exploration, Create-Save und HUD-Stubs | Keine gezielte Wiederholung ohne geänderten Pfad oder neuen Befund |

Beobachtete Ausführungsergebnisse stehen in [Release v0.8.8](releases/v0.8.8.md) und dem mitgelieferten Testprotokoll. Minecraft-UI, echte modifizierte Clients und Server-Langzeitbetrieb können nicht durch Quellcodechecks ersetzt werden.

## Gezielter erster Lauf mit v0.8.8

1. Server und Testclients auf dieselbe neue JAR aktualisieren.
2. Als Nicht-OP `O` → **Claims & Chunkloading**: Team, vorhandene neun Claims und FTB-Quoten vergleichen; mehrere Seiten ansehen.
3. Ohne neue Claims anzulegen den eigenen Karten-Resync verwenden.
4. Als OP2 **Admin: Teams/Cores** → Team auswählen → **Claims & Chunkloading für dieses Team**. Anderes Team prüfen.
5. **Admin: Diagnose** → FTB-Adapter bzw. Core-Audit ausführen; tatsächliche Rückmeldungen im Bericht prüfen.
6. Kleine GUI-Skala, Logout/Rejoin und Serverneustart prüfen. Bei Fehlern Client-/Serverlog und CraftProbe-Export sichern.

FTB-Kartenanzeige und Grundfunktionen sind auf v0.8.7 bereits bestätigt und werden nicht erneut als ungelöst geführt.
