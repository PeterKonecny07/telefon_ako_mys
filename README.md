# Telefon ako mys

Krátky úvod: Táto Android aplikácia umožňuje používať mobilný telefón ako bezdrôtovú Bluetooth myš (HID zariadenie) s využitím vstavaných senzorov pohybu.

## Hlavné funkcie
* **Ovládanie kurzora pohybom:** Využíva gyroskop telefónu na plynulý pohyb kurzora na pripojenom zariadení (PC, notebook, tablet).
* **Bluetooth HID pripojenie:** Funguje ako štandardná Bluetooth myš bez nutnosti inštalovať špeciálny softvér do cieľového počítača.
* **Tlačidlá myši:** Podpora pre ľavé a pravé kliknutie priamo na obrazovke telefónu.
* **Filtrovanie pohybu:** Zabudovaný filter (`OneTimeFilter`) pre presnejšie a stabilnejšie snímanie pohybu bez trasenia.

## Hlavné časti kódu

## activity_main.xml - Používateľské rozhranie 
* **Správa pripojenia:** Prehľadný ukazovateľ stavu, výber cieľového zariadenia z rozbaľovacieho zoznamu (`Spinner`) a tlačidlo na rýchle pripojenie.
* **Bezpečné ovládanie pohybu (Push-to-Move):** Veľká dotyková zóna *„DRŽ PRE POHYB KURZORA“* aktivuje snímanie gyroskopu iba počas držania prsta, čo zabraňuje nechcenému pohybu kurzora pri odložení telefónu.
* **Kompletná náhrada myši:** Dedikované tlačidlá pre ľavý klik, pravý klik a skrolovanie (nahor/nadol).
* **Nastavenie citlivosti v reálnom čase:** Posuvník (`SeekBar`) umožňujúci okamžité prispôsobenie rýchlosti kurzora.

## AndroidManifest.xml - Požiadavky a oprávnenia 
* **Hardvérové požiadavky:** Zariadenie musí obsahovať fyzický **gyroskop** (`sensor.gyroscope`) a podporovať **Bluetooth LE** (`bluetooth_le`).
* **Bluetooth oprávnenia:** Plná podpora pre staršie aj novšie verzie systému Android (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE` pre Android 12+).

## MainActivity.kt - Hlavná aplikačná logika
* **Správa Bluetooth spojenia:** Automaticky vyžiada potrebné povolenia (vrátane Android 12+), načíta zoznam spárovaných zariadení a nadviaže HID spojenie s vybraným hostiteľom.
* **Režim Drž a hýb (Push-to-Move):** Pohyb kurzora je aktívny výhradne počas držania dotykovej zóny, pričom pri každom dotyku sa stav filtra automaticky vynuluje pre maximálnu presnosť.
* **Emulácia tlačidiel a kolieska:** Ľavý a pravý klik simulujú reálne stlačenie a uvoľnenie tlačidla myši (s 50 ms odozvou) a tlačidlá skrolovania odosielajú impulzy kolieska (`wheel`).
* **Dynamická kalibrácia:** Posuvník v reálnom čase upravuje citlivosť gyroskopu v rozsahu 200 – 3000.

## OneEuroFilter.kt - Stabilizácia pohybu 
* **Adaptívne filtrovanie:** Implementácia algoritmu *1€ Filter*, ktorý dynamicky mení silu vyhladzovania na základe aktuálnej rýchlosti zmeny pohybu ruky.
* **Presnosť v pokoji:** Pri pomalom mierení alebo držaní telefónu v pokoji potláča prirodzený tras ruky a šum gyroskopu bez nepríjemného „zasekávania“ kurzora (na rozdiel od obyčajného dead-zone prahu).
* **Nulové oneskorenie pri švihu:** Pri rýchlom presune kurzora automaticky zvyšuje medznú frekvenciu (`cutoff`), vďaka čomu kurzor reaguje okamžite a nezaostáva za pohybom.

## GyroSenzor.kt - Spracovanie dát zo senzora 
* **Snímanie gyroskopu:** Využíva `SensorManager` v hernom režime (`SENSOR_DELAY_GAME`) na zachytenie uhlovej rýchlosti telefónu v osiach Pitch (hore/dole) a Yaw (vľavo/vpravo).
* **Filtration & Deadzone:** Surové dáta najprv vyhladzuje cez `OneEuroFilter` a následne aplikuje mŕtvu zónu (`0.015 rad/s`), aby kurzor v pokoji samovoľne neplával.
* **Sub-pixelová akumulácia:** Presne integruje uhlovú rýchlosť v čase (`dt`), násobí ju nastavenou citlivosťou a ukladá desatinné zvyšky pohybu (`accX`, `accY`), vďaka čomu je aj veľmi pomalé mierenie maximálne plynulé.

## BluetoothHidMouseManager - Bluetooth HID komunikácia 
* **Emulácia hardvérovej myši:** Registruje zariadenie v systéme Android ako štandardný `BluetoothHidDevice` (`SUBCLASS1_MOUSE`), vďaka čomu ho počítač rozpozná ako bežnú myš bez potreby ovládačov.
* **Vlastný USB/Bluetooth HID Deskriptor (`MOUSE_DESCRIPTOR`):** Definuje binárnu štruktúru dátových paketov pre 3 tlačidlá myši, relatívny pohyb v osiach X a Y (`-127` až `127`) a koliesko skrolovania (`Wheel`).
* **Správa spojenia a odosielanie reportov:** Zabezpečuje registráciu SDP profilu, nadviazanie spojenia s vybraným hostiteľom a odosielanie 4-bajtových HID reportov (`sendMouseReport`) v reálnom čase.

## CursorReportSender - Delenie veľkých pohybov 
* **Ochrana proti pretečeniu HID limitov:** Štandardný Bluetooth HID report dokáže v jednom pakete preniesť posun v rozsahu maximálne `-127` až `+127` pixelov.
* **Inteligentné dávkovanie (`MAX_STEP = 120`):** Ak používateľ prudko švihne telefónom a vypočítaný posun (`dx`, `dy`) prekročí limit jedného paketu, tento modul pohyb plynulo rozdelí na viacero menších krokov po max. 120 pixelov, čím zabráni strate presnosti alebo oseknutiu pohybu kurzora.
