#include "esp_camera.h"
#include <WiFi.h>
#include <HTTPClient.h>
#include <WebServer.h>
#include <WiFiUdp.h>
#include <NTPClient.h>

// ========================
//  WiFi beállítások
// ========================
const char* ssid = "T-81C221";
const char* password = "6gqpudPJtMSsw3Ym";

IPAddress local_IP(192, 168, 1, 100);
IPAddress gateway(192, 168, 1, 254);
IPAddress subnet(255, 255, 255, 0);
IPAddress primaryDNS(8, 8, 8, 8);
IPAddress secondaryDNS(8, 8, 4, 4);

// Python szerver (Flask app.py)
const char* serverURL = "http://192.168.1.72:5000/upload";

// ========================
// Időszinkronizáció
// ========================
WiFiUDP ntpUDP;
NTPClient timeClient(ntpUDP, "pool.ntp.org", 3600, 60000); // UTC+1

// ========================
//  Kamera konfiguráció (AI Thinker)
// ========================
camera_config_t config = {
  .pin_pwdn       = 32,
  .pin_reset      = -1,
  .pin_xclk       = 0,
  .pin_sccb_sda   = 26,
  .pin_sccb_scl   = 27,
  .pin_d7         = 35,
  .pin_d6         = 34,
  .pin_d5         = 39,
  .pin_d4         = 36,
  .pin_d3         = 21,
  .pin_d2         = 19,
  .pin_d1         = 18,
  .pin_d0         = 5,
  .pin_vsync      = 25,
  .pin_href       = 23,
  .pin_pclk       = 22,
  .xclk_freq_hz   = 20000000,
  .ledc_timer     = LEDC_TIMER_0,
  .ledc_channel   = LEDC_CHANNEL_0,
  .pixel_format   = PIXFORMAT_JPEG,
  .frame_size     = FRAMESIZE_QVGA,  // kisebb → stabilabb
  .jpeg_quality   = 12,
  .fb_count       = 1
};

WebServer server(80);

// ========================
//  Időbélyeg létrehozása
// ========================
String getTimeStamp() {
  timeClient.update();
  unsigned long epochTime = timeClient.getEpochTime();
  struct tm *ptm = gmtime((time_t *)&epochTime);

  char buf[30];
  sprintf(buf, "%04d-%02d-%02d_%02d-%02d-%02d",
          ptm->tm_year + 1900,
          ptm->tm_mon + 1,
          ptm->tm_mday,
          ptm->tm_hour,
          ptm->tm_min,
          ptm->tm_sec);
  return String(buf);
}

// ========================
//  Feltöltés a Python szerverre
// ========================
bool uploadToServer(camera_fb_t* fb) {
  if (!fb) return false;

  Serial.println("📤 Feltöltés a szerverre...");
  HTTPClient http;
  http.begin(serverURL);

  String boundary = "----ESP32FormBoundary";
  String contentType = "multipart/form-data; boundary=" + boundary;
  http.addHeader("Content-Type", contentType);

  String start = "--" + boundary + "\r\n";
  start += "Content-Disposition: form-data; name=\"image\"; filename=\"photo.jpg\"\r\n";
  start += "Content-Type: image/jpeg\r\n\r\n";

  String end = "\r\n--" + boundary + "--\r\n";

  WiFiClient *stream = http.getStreamPtr();

  // kapcsolat nyitása
  int code = http.POST(start + String((char*)fb->buf, fb->len) + end);

  if (code > 0) {
    Serial.println("✅ HTTP kód: " + String(code));
    Serial.println("📩 Válasz: " + http.getString());
  } else {
    Serial.println("❌ Feltöltés hiba: " + String(code));
  }

  http.end();
  return (code == 200);
}

// ========================
//  /trigger endpoint
// ========================
void handleTrigger() {
  Serial.println("🚨 Trigger érkezett!");
  camera_fb_t* fb = esp_camera_fb_get();

  if (!fb) {
    Serial.println("❌ Kép készítése sikertelen");
    server.send(500, "text/plain", "Capture failed");
    return;
  }

  Serial.println("📸 Kép készítve, méret: " + String(fb->len) + " bytes");
  bool ok = uploadToServer(fb);
  esp_camera_fb_return(fb);

  if (ok) {
    Serial.println("✅ Feltöltés sikeres!");
    server.send(200, "text/plain", "OK");
  } else {
    Serial.println("❌ Feltöltés sikertelen!");
    server.send(500, "text/plain", "Upload failed");
  }
}

// ========================
//  Setup
// ========================
void setup() {
  Serial.begin(115200);
  Serial.println("\n🚀 ESP32-CAM indul...");

  if (!WiFi.config(local_IP, gateway, subnet, primaryDNS, secondaryDNS)) {
    Serial.println("⚠️ Statikus IP beállítása sikertelen!");
  }

  WiFi.begin(ssid, password);
  Serial.print("📡 WiFi csatlakozás");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }

  Serial.println("\n✅ WiFi csatlakoztatva!");
  Serial.print("🌐 Kamera IP: ");
  Serial.println(WiFi.localIP());

  // NTP
  timeClient.begin();
  timeClient.update();
  Serial.println("⏰ Idő szinkronizálva: " + getTimeStamp());

  // Kamera
  esp_err_t err = esp_camera_init(&config);
  if (err != ESP_OK) {
    Serial.printf("❌ Kamera hiba 0x%x\n", err);
    while (true);
  }
  Serial.println("✅ Kamera inicializálva");

  // Webserver
  server.on("/trigger", handleTrigger);
  server.begin();
  Serial.println("🌍 Webserver elindult, /trigger elérhető");
}

// ========================
// Loop
// ========================
void loop() {
  server.handleClient();
}
