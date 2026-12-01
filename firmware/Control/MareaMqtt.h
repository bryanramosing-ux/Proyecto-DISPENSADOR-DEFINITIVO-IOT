#pragma once
#include <WiFi.h>
#include <WiFiMulti.h>
#include <WiFiClientSecure.h>
#include <PubSubClient.h>
#include <time.h>
#include "secrets.h"

WiFiMulti wifiMulti;
WiFiClientSecure transport;
PubSubClient mqtt(transport);
String root = String("dispensador/") + DEVICE_ID + "/";
String topic(const char *leaf) { return root + leaf; }

void beginNetwork(void (*callback)(char*, uint8_t*, unsigned int)) {
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  wifiMulti.addAP(WIFI_SSID, WIFI_PASSWORD);
#ifdef WIFI_SSID2
  wifiMulti.addAP(WIFI_SSID2, WIFI_PASSWORD2);
#endif
#ifdef WIFI_SSID3
  wifiMulti.addAP(WIFI_SSID3, WIFI_PASSWORD3);
#endif
  wifiMulti.run(8000);
  configTime(0, 0, "pool.ntp.org", "time.google.com");
  transport.setCACert(ROOT_CA);
  mqtt.setServer(BROKER_HOST, 8883);
  mqtt.setCallback(callback);
  mqtt.setBufferSize(1024);
}
bool maintain(const char *role) {
  static unsigned long previous = 0;
  static unsigned long wf = 0;
  if (WiFi.status() != WL_CONNECTED && millis() - wf > 5000) { wf = millis(); wifiMulti.run(3000); }
  if (WiFi.status() != WL_CONNECTED || time(nullptr) < 1700000000) {
    static unsigned long dbg = 0;
    if (millis() - dbg > 5000) { dbg = millis(); Serial.printf("[net] wifi=%d hora=%ld\n", (int)WiFi.status(), (long)time(nullptr)); }
    return false;
  }
  if (mqtt.connected()) { mqtt.loop(); return false; }
  if (millis() - previous < 4000) return false;
  previous = millis();
  String client = String(role) + "-" + DEVICE_ID;
  bool ok = mqtt.connect(client.c_str(), BROKER_USER, BROKER_PASSWORD);
  char err[100]; transport.lastError(err, sizeof(err));
  Serial.printf("[mqtt] ok=%d estado=%d tls=%s\n", ok, mqtt.state(), err);
  return ok;
}
