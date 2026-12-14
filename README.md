# PicoController

**EECS 1021 - Pico Controller Library Documentation**
Raspberry Pi Pico 2 W + Java Integration Guide

- **Version:** 3.0
- **Authors:** Amin Mohammadi
- **Course:** EECS 1021 - Object-Oriented Programming

## Table of Contents

1. [Introduction](#1-introduction)
2. [Hardware Requirements](#2-hardware-requirements)
3. [Software Requirements](#3-software-requirements)
4. [Uploading Firmware to the Pico](#4-uploading-firmware-to-the-pico)
5. [What's New in Version 3.0](#whats-new-in-version-30)
6. [What's New in Version 2.0](#whats-new-in-version-20)
7. [Quick Reference Card](#quick-reference-card)
8. [Example Programs](#example-programs)
9. [Pinout References](#pinout-references)

## 1. Introduction

The PicoController library allows you to control a Raspberry Pi Pico 2 / Pico 2 W microcontroller directly from your Java programs. This enables you to:

- Control LEDs and GPIO pins
- Read sensors (temperature, humidity)
- Control servo motors
- Use hardware timers for precise timing
- Read analog sensors, control brightness and speed with PWM, and connect I2C devices
- Create a WiFi Access Point, a live web dashboard and an MQTT broker (Pico 2 W only)

The system consists of two parts:

1. **Firmware** ([`pico_serial_bridge_V3.0.ino`](pico_serial_bridge_V3.0/pico_serial_bridge_V3.0.ino)) - Runs on the Pico, receives commands via USB
2. **Java Library** ([`PicoController.java`](Lab%20examples/src/main/java/PicoController.java)) - Runs on your computer, sends commands to the Pico

## 2. Hardware Requirements

- Raspberry Pi Pico 2 W (recommended; required for the WiFi, web server and MQTT features)
- USB cable (Micro-USB for Pico, USB-C may vary by model)
- Computer (Windows, macOS, or Linux)
- Peripherals:
  - Servo motor (SG90 or similar)
  - DHT11 temperature/humidity sensor
  - Phone or laptop with WiFi (for the web dashboard and MQTT labs)
  - Optional: potentiometer, LED with resistor, and an I2C sensor or display
  - Breadboard and jumper wires

## 3. Software Requirements

### For Firmware Upload (One-Time Setup)

- Arduino IDE 2.x (Download from: <https://www.arduino.cc/en/software>)
- Arduino Pico Board Support (installed via Board Manager)

### For Java Development

- Java JDK 11 or newer
- [jSerialComm](https://fazecast.github.io/jSerialComm/) library (for serial communication)
- IDE (IntelliJ IDEA, VS Code, Eclipse, or similar)

The `Lab examples` folder is a Maven project that already includes jSerialComm:

```xml
<dependency>
    <groupId>com.fazecast</groupId>
    <artifactId>jSerialComm</artifactId>
    <version>2.11.4</version>
</dependency>
```

## 4. Uploading Firmware to the Pico

### Step 1: Install Arduino IDE

- Download Arduino IDE from <https://www.arduino.cc/en/software>
- Install and launch the Arduino IDE

### Step 2: Add Pico Board Support

1. Open Arduino IDE
2. Go to **File → Preferences** (or **Arduino IDE → Settings** on macOS)
3. In "Additional boards manager URLs", add:
   ```
   https://github.com/earlephilhower/arduino-pico/releases/download/global/package_rp2040_index.json
   ```
4. Click **OK**
5. Go to **Tools → Board → Boards Manager**
6. Search for "pico"
7. Install "**Raspberry Pi Pico/RP2040/RP2350**" by Earle F. Philhower, III
8. Wait for installation to complete

### Step 3: Connect the Pico in BOOTSEL Mode

- Unplug the Pico from your computer (if connected)
- Hold down the **BOOTSEL** button on the Pico (small white button)
- While holding BOOTSEL, plug the USB cable into your computer
- Release BOOTSEL after connecting
- The Pico should appear as a USB drive named "UF2_Board"

### Step 4: Upload the Firmware

- Open the file `pico_serial_bridge_V3.0.ino` in Arduino IDE
- Go to **Tools → Board** and select:
  - **Raspberry Pi Pico 2 W** (if you have WiFi version)
- Go to **Tools → Port** and select the Pico's port:
  - Windows: `UF2_Board`, `COM3`, `COM4`, etc.
  - macOS: `/dev/cu.usbmodem*`
  - Linux: `/dev/ttyACM0`
- Click the **Upload** button (→ arrow icon)
- Wait for "Done uploading" message

> **Note:** You only need to upload the firmware ONCE. After uploading, you can run different Java programs without re-uploading.

## What's New in Version 3.0

- **Analog input:** read potentiometers, light sensors and other analog signals on GP26-GP28 (0-4095 or 0-3.3 V).
- **PWM output:** dim LEDs, control motor speed or play tones on a buzzer, with adjustable frequency.
- **I2C:** connect displays and sensors with two wires; scan for devices, write bytes and read registers.
- **Your own web page:** `webSetTitle()` and `webSet()` put any label and value (from any sensor) on the phone page as a plain table; `webSetRefresh()` sets the reload speed and `webClear()` goes back to the weather dashboard.
- **Example programs:** 12 ready-to-run Java examples, one per feature (see [Example Programs](#example-programs) below).

## What's New in Version 2.0

- **WiFi Access Point:** the Pico creates its own WiFi network at `192.168.4.1` (no router needed).
- **Web server:** a live IoT Weather Station page showing DHT11 temperature and humidity, refreshed every 5 seconds.
- **MQTT broker:** a built-in broker on port 1883, with optional auto-publishing of sensor data to `eecs1021/temperature` and `eecs1021/humidity`.
- **More control methods:** change the timer interval or action while it runs, read the servo position, smooth servo moves and sweeps, and separate temperature / humidity readings.
- **More reliable communication:** LED blinking no longer blocks commands, slow operations (starting WiFi, attaching the DHT11) get a longer timeout, and commands over 256 characters are rejected instead of being cut off.
- **New utility:** `getHelp()` lists every command the firmware supports.

## Quick Reference Card

### Connection

| Method | Description |
|---|---|
| `connect()` | Auto-connect to Pico |
| `connect(port)` | Connect on a specific port (e.g., `"COM3"`) |
| `disconnect()` | Disconnect from Pico |
| `isConnected()` | Check if connected |
| `PicoController.listPorts()` | List available serial ports |

### LED

| Method | Description |
|---|---|
| `ledOn()` / `ledOff()` | Control onboard LED |
| `ledToggle()` | Toggle LED state |
| `ledBlink(ms)` | Auto-blink LED (10-10000 ms) |
| `getLedState()` | Returns `"ON"`, `"OFF"` or `"BLINKING"` |

### Hardware Timer

| Method | Description |
|---|---|
| `timerStart(ms, action)` | Start hardware timer (`TOGGLE`, `ON`, `OFF`, `NONE`) |
| `timerStart(ms)` | Start hardware timer with `TOGGLE` |
| `timerStop()` | Stop hardware timer (LED turns off) |
| `timerSetInterval(ms)` | Change interval while running |
| `timerSetAction(action)` | Change action while running |
| `timerStatus()` / `isTimerRunning()` | Get timer status |
| `getTimerInterval()` / `getTimerAction()` | Get current interval / action |

### GPIO

| Method | Description |
|---|---|
| `setPinOutput(pin)` | Set GPIO as output |
| `setPinInput(pin)` / `setPinInputPullup(pin)` | Set GPIO as input / input with pull-up |
| `digitalWrite(pin, high)` | Set GPIO HIGH/LOW |
| `digitalRead(pin)` | Read GPIO state |

### Analog Input

| Method | Description |
|---|---|
| `analogRead(pin)` | Read GP26-GP28 as 0-4095 |
| `analogReadVoltage(pin)` | Read GP26-GP28 in volts (0-3.3) |

### PWM Output

| Method | Description |
|---|---|
| `pwmWrite(pin, duty)` | PWM output, duty 0-255 (128 = 50%) |
| `pwmSetFrequency(hz)` | Set PWM frequency (100-100000 Hz) |
| `pwmStop(pin)` | Stop PWM and set pin LOW |

### I2C

| Method | Description |
|---|---|
| `i2cBegin()` | Start I2C (SDA = GP4, SCL = GP5) |
| `i2cBegin(sda, scl)` / `i2cBegin(sda, scl, hz)` | Start I2C on other pins / speed |
| `i2cScan()` | List connected device addresses |
| `i2cWrite(addr, bytes...)` | Write 1-32 bytes to a device |
| `i2cWriteRegister(addr, reg, value)` | Write one register |
| `i2cRead(addr, count)` | Read 1-32 bytes from a device |
| `i2cReadRegister(addr, reg, count)` | Read bytes starting at a register |
| `i2cEnd()` | Stop I2C |

### Servo

| Method | Description |
|---|---|
| `servoAttach(pin)` | Attach servo (moves to 90°) |
| `servoWrite(angle)` | Set servo angle (0-180) |
| `servoRead()` | Get last commanded angle |
| `servoSmoothMove(angle, stepMs)` | Move smoothly to an angle |
| `servoSweep(start, end, stepMs)` | Sweep between two angles |
| `servoDetach()` | Detach servo |

### DHT11 Sensor

| Method | Description |
|---|---|
| `dhtAttach(pin)` | Attach DHT sensor |
| `dhtRead()` | Read temp + humidity |
| `dhtGetTemperature()` | Read temperature (°C) |
| `dhtGetHumidity()` | Read humidity (%) |
| `dhtDetach()` | Detach DHT sensor |

### WiFi Access Point (Pico 2 W)

| Method | Description |
|---|---|
| `wifiAPStart(ssid, password)` | Start WiFi network (password min 8 chars or `""`) |
| `wifiAPStop()` | Stop WiFi (also stops web server and MQTT) |
| `wifiAPStatus()` | Get AP status |
| `wifiAPGetIP()` | Get AP IP address (`192.168.4.1`) |

### Web Server (Pico 2 W)

| Method | Description |
|---|---|
| `webServerStart()` / `webServerStop()` | Start / stop the web page (port 80) |
| `webSetTitle(text)` | Show your own plain page with this heading |
| `webSet(label, value)` | Add or update one row on your page (max 16 rows) |
| `webSetRefresh(sec)` | How often the phone reloads the page (1-60 s, default 5) |
| `webClear()` | Remove your rows and go back to the weather dashboard |

### MQTT Broker (Pico 2 W)

| Method | Description |
|---|---|
| `mqttStart()` / `mqttStop()` | Start / stop MQTT broker (port 1883) |
| `mqttPublish(topic, message)` | Publish a message to a topic |
| `mqttAutoStart(ms)` / `mqttAutoStop()` | Auto-publish DHT11 data (min 2000 ms) |
| `mqttStatus()` | Get broker status |

### Utility

| Method | Description |
|---|---|
| `ping()` | Test connection |
| `getInfo()` | Get firmware information |
| `getHelp()` | List all firmware commands |
| `sleep(ms)` | Pause execution |

## Example Programs

The [`Lab examples/src/main/java`](Lab%20examples/src/main/java) folder contains one ready-to-run program per feature. Each one explains its wiring at the top. Every example connects with:

```java
boolean connected = pico.connect();
```

If auto-detection picks the wrong port, pass the port yourself, for example `pico.connect("COM3")`.

| File | What it shows |
|---|---|
| `Example01_Connection.java` | Connect, list ports, ping, firmware info and help |
| `Example02_LED.java` | Onboard LED: on, off, toggle and blink |
| `Example03_HardwareTimer.java` | Hardware timer: blink, change interval and action |
| `Example04_GPIO.java` | External LED (GP15) and push button (GP14) |
| `Example05_AnalogInput.java` | Potentiometer on GP26: raw value and voltage |
| `Example06_PWM.java` | LED brightness and buzzer tones |
| `Example07_ServoSG90.java` | SG90 servo (GP9): angles, smooth moves and sweeps |
| `Example08_DHT11.java` | DHT11 temperature and humidity (GP16) |
| `Example09_I2C.java` | I2C scan |
| `Example10_WiFiAccessPoint.java` | WiFi Access Point and the weather dashboard |
| `Example11_MQTT.java` | MQTT broker and publishing messages |
| `Example12_WebDashboard.java` | Your own web page: any sensor, any data |

## Pinout References

| Pico 2 W | DHT11 | Servo SG90 |
|---|---|---|
| ![Pico 2 W pinout](Pico2W-pinout.png) | ![DHT11 pinout](DHT11%20pinout.png) | ![Servo SG90 pinout](Servo%20SG90%20pinout.png) |

Full hardware details are in the [Raspberry Pi Pico 2 W datasheet](RP-pico-2-w-datasheet.pdf).
