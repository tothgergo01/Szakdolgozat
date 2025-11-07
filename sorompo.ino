#include <WiFi.h>
#include <WebServer.h>
#include <NTPClient.h>
#include <WiFiUdp.h>
#include <HTTPClient.h>

// WiFi adatok
const char* ssid = "T-81C221";
const char* password = "6gqpudPJtMSsw3Ym";

// ÁLLÍTSD BE a hálózatod szerint!
IPAddress local_IP(192, 168, 1, 50);
IPAddress gateway(192, 168, 1, 254);
IPAddress subnet(255, 255, 255, 0);
IPAddress primaryDNS(8, 8, 8, 8);
IPAddress secondaryDNS(8, 8, 4, 4);

WebServer server(80);

// NTP időszinkronizáció
WiFiUDP ntpUDP;
NTPClient timeClient(ntpUDP, "pool.ntp.org", 3600, 60000); // UTC+1 (Magyarország)

// Lézer szenzor
const int laserReceiverPin = 4;
bool laserState = true;        // true = lézer érve
bool lastStableState = true;
String lastTriggerTime = "Még nem volt esemény";
int triggerCount = 0;
unsigned long lastChangeTime = 0;

// KAMERA IP - ÁLLÍTSD BE A KAMERA VALÓDI IP-JÉRE!
const char* cameraIP = "192.168.1.100";

// TRIGGER KÜLDÉSE A KAMERÁNAK
void sendTriggerToCamera() {
  Serial.println("📸 Trigger küldése a kamerának...");
  
  HTTPClient http;
  http.begin("http://" + String(cameraIP) + "/trigger");
  int httpCode = http.GET();
  
  if (httpCode == 200) {
    Serial.println("✅ Trigger elküldve a kamerának");
  } else {
    Serial.println("❌ Kamera hiba: " + String(httpCode));
  }
  
  http.end();
}

// Idő formázása
String getFormattedTime() {
  timeClient.update();
  unsigned long epochTime = timeClient.getEpochTime();
  
  struct tm *ptm = gmtime ((time_t *)&epochTime); 
  
  int year = ptm->tm_year + 1900;
  int month = ptm->tm_mon + 1;
  int day = ptm->tm_mday;
  int hour = timeClient.getHours();
  int minute = timeClient.getMinutes();
  int second = timeClient.getSeconds();
  
  char formattedTime[50];
  sprintf(formattedTime, "%04d-%02d-%02d %02d:%02d:%02d", 
          year, month, day, hour, minute, second);
  
  return String(formattedTime);
}

// Web UI
void handleRoot() {
  String html = R"rawliteral(
<!DOCTYPE html>
<html>
<head>
    <title>ESP32 Lézer Szenzor - Élő állapot</title>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <style>
        body {
            font-family: Arial, sans-serif;
            text-align: center;
            background-color: #f4f4f4;
            padding: 20px;
        }
        .container {
            background: white;
            padding: 25px;
            border-radius: 15px;
            box-shadow: 0 4px 8px rgba(0,0,0,0.1);
            display: inline-block;
            max-width: 600px;
            margin: 0 auto;
        }
        .status {
            font-size: 28px;
            font-weight: bold;
            margin: 20px 0;
            padding: 20px;
            border-radius: 10px;
        }
        .status.ok { background-color: #d4edda; color: #155724; }
        .status.fail { background-color: #f8d7da; color: #721c24; }
        .time-info { font-size: 18px; margin: 15px 0; }
        .count { font-size: 20px; color: #333; margin: 10px 0; }
    </style>
</head>
<body>
    <div class="container">
        <h1>🔦 ESP32 Lézer Szenzor</h1>
        <div id="status" class="status">Betöltés...</div>
        <div class="count">🚨 Események száma: <span id="count">0</span></div>
        <div class="time-info">⏰ Utolsó megszakítás: <br><strong id="time">Még nem volt esemény</strong></div>
    </div>

    <script>
        async function refreshData() {
            try {
                const res = await fetch('/status');
                const data = await res.json();

                const statusElem = document.getElementById('status');
                const countElem = document.getElementById('count');
                const timeElem = document.getElementById('time');

                statusElem.textContent = data.status;
                countElem.textContent = data.triggerCount;
                timeElem.textContent = data.lastTriggerTime;

                if (data.status.includes('ÉRVE')) {
                    statusElem.className = 'status ok';
                } else {
                    statusElem.className = 'status fail';
                }
            } catch (err) {
                console.error('Hiba a frissítésnél:', err);
            }
        }

        setInterval(refreshData, 1000);
        refreshData();
    </script>
</body>
</html>
)rawliteral";

  server.send(200, "text/html", html);
}


// JSON státusz
void handleStatus() {
  String laserStatus = laserState ? "✅ ÉRVE" : "🚨 MEGSZAKADT";
  String json = "{";
  json += "\"status\":\"" + laserStatus + "\",";
  json += "\"lastTriggerTime\":\"" + lastTriggerTime + "\",";
  json += "\"triggerCount\":\"" + String(triggerCount) + "\"";
  json += "}";
  server.send(200, "application/json", json);
}

void setup() {
  Serial.begin(115200);
  
  pinMode(laserReceiverPin, INPUT_PULLUP); // 👈 stabilizálás!
  Serial.println("🔦 Lézer szenzor inicializálva - D4 pin");

  if (!WiFi.config(local_IP, gateway, subnet, primaryDNS, secondaryDNS)) {
    Serial.println("⚠️ Statikus IP beállítás sikertelen!");
  }
  
  WiFi.begin(ssid, password);
  Serial.print("📡 Csatlakozás a WiFi-hez...");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("\n✅ WiFi csatlakoztatva!");
  Serial.print("🌐 IP cím: ");
  Serial.println(WiFi.localIP());

  timeClient.begin();
  timeClient.setTimeOffset(3600);
  Serial.println("⏰ Időszinkronizáció indítva...");

  server.on("/", handleRoot);
  server.on("/status", handleStatus);
  server.begin();
  Serial.println("🌍 Webszerver elindult");
}

// ----  Stabil állapotfigyelés ----
void loop() {
  server.handleClient();
  timeClient.update();

  bool currentState = digitalRead(laserReceiverPin);
  unsigned long now = millis();

  // Ha változott a jelszint, jegyezzük meg az időt
  if (currentState != lastStableState) {
    lastChangeTime = now;
    lastStableState = currentState;
  }

  // Ha már 1000 ms óta stabil az új állapot
  if ((now - lastChangeTime) > 1000) {
    if (currentState != laserState) {
      laserState = currentState;

      if (!laserState) {
        lastTriggerTime = getFormattedTime();
        triggerCount++;

        Serial.println("🚨 RIASZTÁS - Lézer 1 mp-ig megszakadt!");
        Serial.println("⏰ Időpont: " + lastTriggerTime);
        Serial.println("🔢 Esemény száma: " + String(triggerCount));
        sendTriggerToCamera();
      } else {
        Serial.println("✅ Lézer sugár helyreállítva - " + getFormattedTime());
      }
    }
  }

  delay(20);
}
