SZAKDOLGOZAT – GateCam Rendszer
Készítette: Tóth Gergő
Dátum: 2025

------------------------------------
1. PROJEKT LEÍRÁSA
------------------------------------
A projekt egy kameraképeket kezelő és lézeres érzékelést megjelenítő rendszer,
amely két részből áll:
- egy Android alkalmazásból (GateCam)
- és egy Python alapú Flask szerverből (camera-server).

A rendszer célja, hogy az ESP32 által készített képeket feldolgozza, megjelenítse,
valamint valós idejű értesítést küldjön, ha új kép érkezik.

------------------------------------
2. FŐBB FUNKCIÓK
------------------------------------
• Képfeltöltés és megjelenítés időbélyeggel
• Lézer állapot valós idejű lekérdezése
• WebSocket alapú értesítés új kép érkezésekor
• TensorFlow Lite alapú képosztályozás
• Modern, AI által javasolt felhasználói felület (főmenü, modulok)

------------------------------------
3. PROJEKT FELÉPÍTÉSE
------------------------------------
- /AndroidApp/       → Android Studio projekt (Java)
- /camera-server/    → Flask alapú Python szerver
- /uploads/          → Feltöltött képek könyvtára
- /db.json           → A képek metaadatait tároló adatbázis

------------------------------------
4. FUTTATÁSI ÚTMUTATÓ
------------------------------------
1 **Python szerver indítása**
   - Telepítsd a szükséges csomagokat:
       pip install flask flask-sock gevent gevent-websocket
   - Futtatás:
       python app.py
   - Alapértelmezett port: 5000  
     Helyi elérés: http://127.0.0.1:5000  
     Külső elérés (pl. mobilról): http://<külső_IP>:5000

2 **Android alkalmazás futtatása**
   - Nyisd meg az Android Studio-ban a "GateCam" projektet.
   - A `Config.java` fájlban add meg a szerver címét:
       BASE_URL = "http://<szerver_IP>:5000"
       WS_URL = "ws://<szerver_IP>:5000/ws"
   - Fordítsd le és futtasd a fizikai eszközön vagy emulátoron.

------------------------------------
5. KAPCSOLAT / KÉSZÍTŐ
------------------------------------
Készítette: Tóth Gergő
Debreceni Egyetem  
Szakdolgozat – 2025  

