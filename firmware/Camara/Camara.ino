#include <algorithm>
#include "MareaMqtt.h"
#include "esp_camera.h"

// Mapa AI Thinker ESP32-CAM con OV2640. Verificar antes de cargar.
bool cameraReady=false, requested=false;
int retries=0;
void command(char *name, uint8_t *payload, unsigned int len) {
  if(topic("camera/request")==name && len==7 && memcmp(payload,"capture",7)==0) requested=true;
}
bool initCamera(){
  camera_config_t c={};
  c.ledc_channel=LEDC_CHANNEL_0; c.ledc_timer=LEDC_TIMER_0;
  c.pin_d0=5; c.pin_d1=18; c.pin_d2=19; c.pin_d3=21;
  c.pin_d4=36; c.pin_d5=39; c.pin_d6=34; c.pin_d7=35;
  c.pin_xclk=0; c.pin_pclk=22; c.pin_vsync=25; c.pin_href=23;
  c.pin_sccb_sda=26; c.pin_sccb_scl=27; c.pin_pwdn=32; c.pin_reset=-1;
  c.xclk_freq_hz=20000000; c.pixel_format=PIXFORMAT_JPEG;
  bool ps=psramFound();
  c.frame_size=ps?FRAMESIZE_VGA:FRAMESIZE_QVGA; c.jpeg_quality=ps?12:15; c.fb_count=1;
  c.fb_location=ps?CAMERA_FB_IN_PSRAM:CAMERA_FB_IN_DRAM;
  if(esp_camera_init(&c)!=ESP_OK) return false;
  sensor_t *sn=esp_camera_sensor_get();
  if(sn){ sn->set_whitebal(sn,1); sn->set_awb_gain(sn,1); sn->set_wb_mode(sn,0); sn->set_exposure_ctrl(sn,1); sn->set_gain_ctrl(sn,1); sn->set_lenc(sn,1); }
  return true;
}
void setup(){
  setCpuFrequencyMhz(160); // menos calor en la placa
  pinMode(4,OUTPUT); digitalWrite(4,LOW); // Apaga el flash para evitar calor y sobreexposición
  Serial.begin(115200); cameraReady=initCamera();
  pinMode(4,OUTPUT); digitalWrite(4,LOW);
  Serial.println(cameraReady?"Camara lista":"Error al iniciar OV2640");
  beginNetwork(command);
}
void loop(){
  if(maintain("camera")) mqtt.subscribe(topic("camera/request").c_str());
  if(requested && mqtt.connected()){
    requested=false;
    if(!cameraReady) return;
    // El único búfer puede contener una imagen anterior a esta visita.
    // Descarta varios cuadros para que el sensor ajuste exposición y balance de blancos.
    for(int i=0;i<2;i++){
      camera_fb_t *previous=esp_camera_fb_get();
      if(!previous){ if(retries++<2) requested=true; delay(300); return; }
      esp_camera_fb_return(previous);
      delay(60);
    }
    camera_fb_t *frame=esp_camera_fb_get();
    if(frame){
      retries=0;
      if(frame->len<=100000 && mqtt.beginPublish(topic("jpeg").c_str(),frame->len,false)){
        size_t offset=0;
        while(offset<frame->len){
          size_t count=std::min(size_t(4096),frame->len-offset);
          if(mqtt.write(frame->buf+offset,count)!=count){transport.stop();break;}
          offset+=count;
        }
        if(offset==frame->len) mqtt.endPublish();
      }
      esp_camera_fb_return(frame);
    }
  }
  delay(2);
}
