/**
 * =============================================================================
 *                EECS 1021 - PICO SERIAL BRIDGE FIRMWARE V3.0
 *                    Java-to-Pico Communication Layer
 * =============================================================================
 *
 * AUTHOR: Amin Mohammadi
 *
 * This firmware turns the Raspberry Pi Pico 2 / Pico 2 W into a "peripheral"
 * that can be controlled from Java code running on your computer.
 *
 * COMPATIBILITY:
 * --------------
 * This code works on BOTH Pico and Pico W boards automatically!
 *
 * HOW IT WORKS:
 * -------------
 *   1. Upload this firmware to your Pico (do this ONCE)
 *   2. Write Java code using the PicoController library
 *   3. Your Java program sends commands over USB serial
 *   4. The Pico receives and executes those commands
 *
 * SUPPORTED COMMANDS:
 * -------------------
 *   LED_ON           - Turn the onboard LED on
 *   LED_OFF          - Turn the onboard LED off
 *   LED_TOGGLE       - Toggle the LED state
 *   LED_BLINK,<ms>   - Blink LED with specified delay (e.g., LED_BLINK,500)
 *   LED_STATE        - Get current LED state (returns "ON" or "OFF")
 *   TIMER_START,<ms>,<action> - Start hardware timer (action: TOGGLE, ON, OFF, NONE)
 *   TIMER_STOP       - Stop hardware timer
 *   TIMER_STATUS     - Get timer status
 *   TIMER_INTERVAL,<ms> - Change timer interval while running
 *   TIMER_ACTION,<action> - Change timer action while running
 *   GPIO_HIGH,<pin>  - Set a GPIO pin HIGH (e.g., GPIO_HIGH,15)
 *   GPIO_LOW,<pin>   - Set a GPIO pin LOW
 *   GPIO_READ,<pin>  - Read a GPIO pin value (returns "HIGH" or "LOW")
 *   GPIO_MODE,<pin>,<mode> - Set pin mode (mode: INPUT, OUTPUT, INPUT_PULLUP)
 *   ANALOG_READ,<pin> - Read analog voltage on GP26-GP28 (returns 0-4095, 0-3.3V)
 *   PWM_WRITE,<pin>,<duty> - Output PWM with duty 0-255 (e.g., PWM_WRITE,15,128 = 50%)
 *   PWM_FREQ,<hz>    - Set PWM frequency 100-100000 Hz (default 1000, applies to next PWM_WRITE)
 *   PWM_STOP,<pin>   - Stop PWM and drive the pin LOW
 *   I2C_BEGIN[,<sda>,<scl>[,<hz>]] - Start I2C bus (default SDA=GP4, SCL=GP5, 100000 Hz)
 *   I2C_SCAN         - List connected I2C device addresses (e.g., "0x3C,0x76" or "NONE")
 *   I2C_WRITE,<addr>,<byte>[,<byte>...] - Write 1-32 bytes to a device
 *   I2C_READ,<addr>,<count> - Read 1-32 bytes from a device (returns "0x12,0x34,...")
 *   I2C_READ_REG,<addr>,<reg>,<count> - Read 1-32 bytes starting at a register
 *   I2C_END          - Stop the I2C bus
 *                      (numbers may be decimal or hex, e.g., 60 or 0x3C)
 *   SERVO_ATTACH,<pin> - Attach servo to a GPIO pin (e.g., SERVO_ATTACH,9)
 *   SERVO_WRITE,<angle> - Set servo angle 0-180 degrees (e.g., SERVO_WRITE,90)
 *   SERVO_READ       - Get current servo position (returns angle)
 *   SERVO_DETACH     - Detach servo and release pin
 *   DHT_ATTACH,<pin> - Attach DHT11 sensor (e.g., DHT_ATTACH,16)
 *   DHT_READ         - Read temperature and humidity (returns "temp,humidity")
 *   DHT_TEMP         - Read only temperature in Celsius
 *   DHT_HUMIDITY     - Read only humidity percentage
 *   DHT_DETACH       - Detach DHT11 sensor
 *   WIFI_AP_START,<ssid>,<pass> - Start WiFi Access Point (pass: min 8 chars, or empty for open)
 *   WIFI_AP_STOP     - Stop Access Point (also stops web server and MQTT broker)
 *   WIFI_AP_STATUS   - Get AP status (returns "ACTIVE,ssid,ip,clients" or "INACTIVE")
 *   WIFI_AP_IP       - Get AP IP address (usually 192.168.4.1)
 *   WEB_START        - Start weather dashboard web server on port 80 (AP must be active)
 *   WEB_STOP         - Stop web server
 *   WEB_TITLE,<text> - Switch to a plain custom page and set its heading
 *   WEB_SET,<label>,<value> - Add or update a row on the custom page (max 16 rows)
 *                      (e.g., WEB_SET,Distance,42 cm). Using WEB_TITLE or WEB_SET
 *                      replaces the weather dashboard with the custom page.
 *   WEB_CLEAR        - Remove all custom rows and go back to the weather dashboard
 *   WEB_REFRESH,<sec> - How often the phone reloads the page, 1-60 s (default 5)
 *   MQTT_START       - Start MQTT broker on port 1883 (AP must be active)
 *   MQTT_STOP        - Stop MQTT broker
 *   MQTT_STATUS      - Get broker status (returns "RUNNING,clients,subs,AUTO_ON|AUTO_OFF" or "STOPPED")
 *   MQTT_PUBLISH,<topic>,<msg> - Publish a message to all subscribers of a topic
 *   MQTT_AUTO_START,<ms> - Auto-publish DHT11 data every <ms> (min 2000) to
 *                          eecs1021/temperature and eecs1021/humidity
 *   MQTT_AUTO_STOP   - Stop auto-publishing
 *   PING             - Test connection (returns "PONG")
 *   INFO             - Get board information
 *   HELP             - List all commands (multi-line, terminated by "OK:END_HELP")
 *
 * RESPONSE FORMAT:
 * ----------------
 *   Every command is one line ending in '\n' (max 256 characters, case-insensitive
 *   except SSID/password, MQTT topic/message and web page text). Every command gets exactly one
 *   reply line:
 *     OK               - Success, no data
 *     OK:<data>        - Success with data (e.g., OK:PONG, OK:23.5,61.0)
 *     ERROR:<message>  - Failure (e.g., ERROR:NO_SERVO_ATTACHED)
 *   On boot the Pico prints "READY:EECS1021_PICO_BRIDGE".
 *
 **/

#include <Arduino.h>
#include <Servo.h>
#include <Wire.h>
#include "pico/stdlib.h"
#include "hardware/timer.h"
#include "hardware/irq.h"
#include <WiFi.h>

// =============================================================================
//                              CONSTANTS
// =============================================================================

// LED_BUILTIN is automatically defined by Arduino-Pico framework:
//   - On Pico: GPIO 25
//   - On Pico W: CYW43 WiFi chip LED

#define SERIAL_BAUD       115200
#define COMMAND_BUFFER    256     // Max command length (fits WiFi credentials and 32-byte I2C writes)
#define I2C_MAX_BYTES     32      // Max bytes per I2C read/write command

// =============================================================================
//                           GLOBAL STATE
// =============================================================================

bool ledState = false;
bool blinkMode = false;
int blinkDelay = 500;
unsigned long lastBlinkToggle = 0;
String inputBuffer = "";

// Hardware Timer State
volatile bool timerActive = false;
volatile bool timerLedState = false;
volatile int timerInterval = 500;
volatile int timerAction = 0;  // 0=TOGGLE, 1=ON, 2=OFF, 3=NONE
struct repeating_timer hardwareTimer;

// Servo State
Servo myServo;
bool servoAttached = false;
int currentServoPin = -1;
int currentServoAngle = 90;

// DHT11 Sensor State
bool dhtAttached = false;
int currentDhtPin = -1;
float lastTemperature = NAN;
float lastHumidity = NAN;

// I2C State
TwoWire* i2cBus = nullptr;   // &Wire (I2C0) or &Wire1 (I2C1), chosen from the pins
int i2cSdaPin = -1;
int i2cSclPin = -1;

// WiFi AP State (Lab 6)
bool wifiAPActive = false;
char wifiAPSSID[33] = "";

// Web Server State (Lab 6)
WiFiServer* webServer = nullptr;
bool webServerActive = false;
unsigned long lastWebDhtReadTime = 0;
float cachedWebTemp = NAN;
float cachedWebHumid = NAN;

// Custom web page set from Java (WEB_TITLE / WEB_SET). Until one of these is
// used, the web server shows the built-in weather dashboard instead.
#define MAX_WEB_FIELDS 16
#define DEFAULT_WEB_TITLE "EECS 1021 Pico"
bool webCustomPage = false;
String webTitle = DEFAULT_WEB_TITLE;
String webLabels[MAX_WEB_FIELDS];
String webValues[MAX_WEB_FIELDS];
int webFieldCount = 0;
int webRefreshSeconds = 5;

// MQTT Broker State (Lab 6)
#define MAX_MQTT_CLIENTS 5
#define MAX_MQTT_SUBS 20
#define MQTT_PORT 1883

struct MQTTClientInfo {
    WiFiClient client;
    bool connected;
    String clientId;
};

struct MQTTSub {
    String topic;
    int clientIdx;
};

MQTTClientInfo mqttClients[MAX_MQTT_CLIENTS];
MQTTSub mqttSubs[MAX_MQTT_SUBS];
int mqttSubCount = 0;
WiFiServer* mqttServer = nullptr;
bool mqttBrokerActive = false;
bool mqttAutoPublishActive = false;
unsigned long mqttAutoInterval = 5000;
unsigned long lastMqttAutoPublish = 0;

// =============================================================================
//                         COMMAND HANDLERS
// =============================================================================

/**
 * Send an OK response with optional data
 */
void respondOK(const char* data = nullptr) {
    if (data) {
        Serial.print("OK:");
        Serial.println(data);
    } else {
        Serial.println("OK");
    }
    Serial.flush();
}

/**
 * Send an error response with message
 */
void respondError(const char* message) {
    Serial.print("ERROR:");
    Serial.println(message);
    Serial.flush();
}

/**
 * Turn onboard LED on
 */
void cmdLedOn() {
    ledState = true;
    blinkMode = false;
    digitalWrite(LED_BUILTIN, HIGH);
    respondOK("LED_ON");
}

/**
 * Turn onboard LED off
 */
void cmdLedOff() {
    ledState = false;
    blinkMode = false;
    digitalWrite(LED_BUILTIN, LOW);
    respondOK("LED_OFF");
}

/**
 * Toggle onboard LED
 */
void cmdLedToggle() {
    ledState = !ledState;
    blinkMode = false;
    digitalWrite(LED_BUILTIN, ledState ? HIGH : LOW);
    respondOK(ledState ? "LED_ON" : "LED_OFF");
}

/**
 * Start blinking with specified delay
 */
void cmdLedBlink(int delayMs) {
    if (delayMs < 10 || delayMs > 10000) {
        respondError("DELAY_OUT_OF_RANGE (10-10000)");
        return;
    }
    blinkMode = true;
    blinkDelay = delayMs;
    char response[32];
    snprintf(response, sizeof(response), "BLINKING,%d", delayMs);
    respondOK(response);
}

/**
 * Get current LED state
 */
void cmdLedState() {
    if (blinkMode) {
        respondOK("BLINKING");
    } else {
        respondOK(ledState ? "ON" : "OFF");
    }
}

/**
 * GPIO control commands
 */
void cmdGpioHigh(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    digitalWrite(pin, HIGH);
    respondOK();
}

void cmdGpioLow(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    digitalWrite(pin, LOW);
    respondOK();
}

void cmdGpioRead(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    int value = digitalRead(pin);
    respondOK(value == HIGH ? "HIGH" : "LOW");
}

void cmdGpioMode(int pin, const String& mode) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }

    if (mode == "INPUT") {
        pinMode(pin, INPUT);
        respondOK();
    } else if (mode == "OUTPUT") {
        pinMode(pin, OUTPUT);
        respondOK();
    } else if (mode == "INPUT_PULLUP") {
        pinMode(pin, INPUT_PULLUP);
        respondOK();
    } else {
        respondError("INVALID_MODE (INPUT, OUTPUT, INPUT_PULLUP)");
    }
}

/**
 * Info and utility commands
 */
void cmdPing() {
    respondOK("PONG");
}

void cmdInfo() {
    respondOK("PICO,pico_serial_bridge,V3.0");
}

void cmdHelp() {
    Serial.println("COMMANDS:");
    Serial.println("  LED_ON, LED_OFF, LED_TOGGLE, LED_BLINK,<ms>, LED_STATE");
    Serial.println("  TIMER_START,<ms>,<action>, TIMER_STOP, TIMER_STATUS");
    Serial.println("  TIMER_INTERVAL,<ms>, TIMER_ACTION,<action>");
    Serial.println("  Timer actions: TOGGLE, ON, OFF, NONE");
    Serial.println("  GPIO_HIGH,<pin>, GPIO_LOW,<pin>, GPIO_READ,<pin>");
    Serial.println("  GPIO_MODE,<pin>,<INPUT|OUTPUT|INPUT_PULLUP>");
    Serial.println("  ANALOG_READ,<pin 26-28>");
    Serial.println("  PWM_WRITE,<pin>,<0-255>, PWM_FREQ,<hz>, PWM_STOP,<pin>");
    Serial.println("  I2C_BEGIN[,<sda>,<scl>[,<hz>]], I2C_SCAN, I2C_END");
    Serial.println("  I2C_WRITE,<addr>,<byte>..., I2C_READ,<addr>,<count>, I2C_READ_REG,<addr>,<reg>,<count>");
    Serial.println("  SERVO_ATTACH,<pin>, SERVO_WRITE,<angle>, SERVO_READ, SERVO_DETACH");
    Serial.println("  DHT_ATTACH,<pin>, DHT_READ, DHT_TEMP, DHT_HUMIDITY, DHT_DETACH");
    Serial.println("  WIFI_AP_START,<ssid>,<pass>, WIFI_AP_STOP, WIFI_AP_STATUS, WIFI_AP_IP");
    Serial.println("  WEB_START, WEB_STOP");
    Serial.println("  WEB_TITLE,<text>, WEB_SET,<label>,<value>, WEB_CLEAR, WEB_REFRESH,<sec>");
    Serial.println("  MQTT_START, MQTT_STOP, MQTT_STATUS, MQTT_PUBLISH,<topic>,<msg>");
    Serial.println("  MQTT_AUTO_START,<ms>, MQTT_AUTO_STOP");
    Serial.println("  PING, INFO, HELP");
    respondOK("END_HELP");
}

// =============================================================================
//                         SERVO CONTROL COMMANDS
// =============================================================================

/**
 * Attach servo to a GPIO pin
 */
void cmdServoAttach(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    
    // Detach existing servo if attached
    if (servoAttached) {
        myServo.detach();
    }
    
    // Attach servo with standard pulse widths (544-2400 microseconds)
    myServo.attach(pin, 544, 2400);
    servoAttached = true;
    currentServoPin = pin;
    
    // Set to center position
    myServo.write(90);
    currentServoAngle = 90;
    
    char response[32];
    snprintf(response, sizeof(response), "SERVO_ATTACHED,%d", pin);
    respondOK(response);
}

/**
 * Set servo angle (0-180 degrees)
 */
void cmdServoWrite(int angle) {
    if (!servoAttached) {
        respondError("NO_SERVO_ATTACHED");
        return;
    }
    
    if (angle < 0 || angle > 180) {
        respondError("ANGLE_OUT_OF_RANGE (0-180)");
        return;
    }
    
    myServo.write(angle);
    currentServoAngle = angle;
    
    char response[32];
    snprintf(response, sizeof(response), "SERVO_POSITION,%d", angle);
    respondOK(response);
}

/**
 * Read current servo position
 */
void cmdServoRead() {
    if (!servoAttached) {
        respondError("NO_SERVO_ATTACHED");
        return;
    }
    
    char response[16];
    snprintf(response, sizeof(response), "%d", currentServoAngle);
    respondOK(response);
}

/**
 * Detach servo and release the pin
 */
void cmdServoDetach() {
    if (!servoAttached) {
        respondError("NO_SERVO_ATTACHED");
        return;
    }
    
    myServo.detach();
    servoAttached = false;
    currentServoPin = -1;
    
    respondOK("SERVO_DETACHED");
}

// =============================================================================
//                         DHT11 SENSOR COMMANDS
//                     NO EXTERNAL LIBRARY - GPIO BIT-BANGING
// =============================================================================

/**
 * Read raw data from DHT11 sensor using GPIO bit-banging
 * This implements the DHT11 protocol manually without external libraries!
 * 
 * DHT11 Protocol:
 * 1. MCU pulls line LOW for 18ms (start signal)
 * 2. MCU pulls line HIGH for 20-40μs
 * 3. DHT11 responds with 40 bits of data (5 bytes):
 *    - Byte 0: Humidity integer part
 *    - Byte 1: Humidity decimal part
 *    - Byte 2: Temperature integer part
 *    - Byte 3: Temperature decimal part (+ sign bit)
 *    - Byte 4: Checksum (sum of bytes 0-3)
 * 
 * Each bit timing:
 * - 0: 26-28μs HIGH pulse
 * - 1: 70μs HIGH pulse
 */
bool dht11ReadRaw(uint8_t data[5]) {
    uint8_t j = 0, i;

    // Clear data array
    data[0] = data[1] = data[2] = data[3] = data[4] = 0;

    // === STEP 1: Send start signal ===
    // Pull pin LOW for 18ms
    pinMode(currentDhtPin, OUTPUT);
    digitalWrite(currentDhtPin, LOW);
    delay(18);
    
    // Pull pin HIGH for 40μs
    digitalWrite(currentDhtPin, HIGH);
    delayMicroseconds(40);
    
    // === STEP 2: Switch to input mode to read response ===
    pinMode(currentDhtPin, INPUT_PULLUP);
    
    // === STEP 3: DHT11 pulls LOW for ~80μs, then HIGH for ~80μs (response) ===
    // Wait for DHT11 to pull LOW
    uint32_t timeout = micros();
    while (digitalRead(currentDhtPin) == HIGH) {
        if ((micros() - timeout) > 100) return false;  // Timeout
    }
    
    // Wait for DHT11 to pull HIGH
    timeout = micros();
    while (digitalRead(currentDhtPin) == LOW) {
        if ((micros() - timeout) > 100) return false;  // Timeout
    }
    
    // Wait for DHT11 to pull LOW (start of data)
    timeout = micros();
    while (digitalRead(currentDhtPin) == HIGH) {
        if ((micros() - timeout) > 100) return false;  // Timeout
    }

    // === STEP 4: Read 40 bits (5 bytes) ===
    for (i = 0; i < 40; i++) {
        // Wait for pin to go HIGH (start of bit transmission)
        timeout = micros();
        while (digitalRead(currentDhtPin) == LOW) {
            if ((micros() - timeout) > 100) return false;  // Timeout
        }
        
        // Measure how long pin stays HIGH
        uint32_t bitStart = micros();
        timeout = micros();
        while (digitalRead(currentDhtPin) == HIGH) {
            if ((micros() - timeout) > 100) return false;  // Timeout
        }
        uint32_t bitDuration = micros() - bitStart;
        
        // Shift data and add new bit
        data[j / 8] <<= 1;
        
        // If HIGH pulse > 40μs, it's a '1' bit (typically 70μs)
        // If HIGH pulse < 40μs, it's a '0' bit (typically 26-28μs)
        if (bitDuration > 40) {
            data[j / 8] |= 1;
        }
        
        j++;
    }

    // === STEP 5: Verify checksum ===
    uint8_t checksum = data[0] + data[1] + data[2] + data[3];
    if (data[4] != checksum) {
        return false;  // Checksum mismatch
    }

    return true;
}

/**
 * Attach DHT11 sensor to a GPIO pin
 */
void cmdDhtAttach(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    
    dhtAttached = true;
    currentDhtPin = pin;
    
    // Initialize pin
    pinMode(currentDhtPin, INPUT_PULLUP);
    
    // Give sensor time to initialize
    delay(1000);
    
    char response[32];
    snprintf(response, sizeof(response), "DHT11_ATTACHED,%d", pin);
    respondOK(response);
}

/**
 * Read both temperature and humidity from DHT11 sensor
 * Returns: "temperature,humidity" or error
 */
void cmdDhtRead() {
    if (!dhtAttached) {
        respondError("NO_DHT_ATTACHED");
        return;
    }
    
    uint8_t data[5];
    
    // Try reading up to 3 times (DHT11 can be unreliable)
    bool success = false;
    for (int attempt = 0; attempt < 3; attempt++) {
        if (dht11ReadRaw(data)) {
            success = true;
            break;
        }
        delay(100);  // Wait before retry
    }
    
    if (!success) {
        respondError("READ_FAILED");
        return;
    }
    
    // Parse DHT11 data
    // DHT11 format: Integer.Decimal for both humidity and temperature
    float humidity = data[0] + (data[1] & 0x0F) * 0.1;
    float temperature = data[2] + (data[3] & 0x0F) * 0.1;
    
    // Check for negative temperature (bit 7 of data[3])
    if (data[3] & 0x80) {
        temperature = -temperature;
    }
    
    // Validate ranges (DHT11 specs: 0-50°C, 20-90% RH)
    if (humidity < 0 || humidity > 100 || temperature < -40 || temperature > 80) {
        respondError("INVALID_DATA");
        return;
    }
    
    // Store last valid readings
    lastTemperature = temperature;
    lastHumidity = humidity;
    
    // Format response: "temp,humidity"
    char response[32];
    snprintf(response, sizeof(response), "%.1f,%.1f", temperature, humidity);
    respondOK(response);
}

/**
 * Read only temperature from DHT11 sensor
 * Returns: temperature in Celsius
 */
void cmdDhtTemp() {
    if (!dhtAttached) {
        respondError("NO_DHT_ATTACHED");
        return;
    }
    
    uint8_t data[5];
    
    if (!dht11ReadRaw(data)) {
        respondError("READ_FAILED");
        return;
    }
    
    // Parse temperature from DHT11 data
    float temperature = data[2] + (data[3] & 0x0F) * 0.1;
    
    // Check for negative temperature
    if (data[3] & 0x80) {
        temperature = -temperature;
    }
    
    lastTemperature = temperature;
    
    char response[16];
    snprintf(response, sizeof(response), "%.1f", temperature);
    respondOK(response);
}

/**
 * Read only humidity from DHT11 sensor
 * Returns: humidity percentage
 */
void cmdDhtHumidity() {
    if (!dhtAttached) {
        respondError("NO_DHT_ATTACHED");
        return;
    }
    
    uint8_t data[5];
    
    if (!dht11ReadRaw(data)) {
        respondError("READ_FAILED");
        return;
    }
    
    // Parse humidity from DHT11 data
    float humidity = data[0] + (data[1] & 0x0F) * 0.1;
    
    lastHumidity = humidity;
    
    char response[16];
    snprintf(response, sizeof(response), "%.1f", humidity);
    respondOK(response);
}

/**
 * Detach DHT11 sensor and release resources
 */
void cmdDhtDetach() {
    if (!dhtAttached) {
        respondError("NO_DHT_ATTACHED");
        return;
    }
    
    dhtAttached = false;
    currentDhtPin = -1;
    lastTemperature = NAN;
    lastHumidity = NAN;
    
    respondOK("DHT11_DETACHED");
}

// =============================================================================
//                    PARAMETER HELPERS (ANALOG / PWM / I2C)
// =============================================================================

/**
 * Parse a decimal ("60") or hex ("0x3C") number.
 * Returns false if the text is not a valid number.
 */
bool parseNumber(const String& text, long& value) {
    String s = text;
    s.trim();
    bool hex = s.startsWith("0X") || s.startsWith("0x");
    const char* digits = s.c_str() + (hex ? 2 : 0);
    char* end;
    value = strtol(digits, &end, hex ? 16 : 10);
    return end != digits && *end == '\0';
}

/**
 * Split comma-separated text into parts.
 * Returns the number of parts, or -1 if there are more than maxParts.
 */
int splitParams(const String& text, String parts[], int maxParts) {
    int count = 0;
    int start = 0;
    while (true) {
        if (count >= maxParts) return -1;
        int comma = text.indexOf(',', start);
        if (comma < 0) {
            parts[count++] = text.substring(start);
            return count;
        }
        parts[count++] = text.substring(start, comma);
        start = comma + 1;
    }
}

/**
 * Check whether a pin is already used by the servo, DHT11 or I2C bus.
 * Returns an error message, or nullptr if the pin is free.
 */
const char* pinInUse(int pin, bool checkI2c = true) {
    if (servoAttached && pin == currentServoPin) return "PIN_IN_USE_BY_SERVO";
    if (dhtAttached && pin == currentDhtPin) return "PIN_IN_USE_BY_DHT";
    if (checkI2c && i2cBus != nullptr && (pin == i2cSdaPin || pin == i2cSclPin)) return "PIN_IN_USE_BY_I2C";
    return nullptr;
}

// =============================================================================
//                    ANALOG INPUT & PWM OUTPUT COMMANDS
// =============================================================================

/**
 * Read the analog voltage on an ADC pin (GP26, GP27 or GP28).
 * Returns 0-4095, where 0 = 0V and 4095 = 3.3V.
 */
void cmdAnalogRead(int pin) {
    if (pin < 26 || pin > 28) {
        respondError("INVALID_ADC_PIN (26-28)");
        return;
    }
    char response[16];
    snprintf(response, sizeof(response), "%d", analogRead(pin));
    respondOK(response);
}

/**
 * Output a PWM signal. Duty 0 = always LOW, 255 = always HIGH.
 */
void cmdPwmWrite(int pin, int duty) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    if (duty < 0 || duty > 255) {
        respondError("DUTY_OUT_OF_RANGE (0-255)");
        return;
    }
    const char* conflict = pinInUse(pin);
    if (conflict) {
        respondError(conflict);
        return;
    }
    analogWrite(pin, duty);
    char response[32];
    snprintf(response, sizeof(response), "PWM,%d,%d", pin, duty);
    respondOK(response);
}

/**
 * Set the PWM frequency used by the next PWM_WRITE commands.
 */
void cmdPwmFreq(int hz) {
    if (hz < 100 || hz > 100000) {
        respondError("FREQ_OUT_OF_RANGE (100-100000)");
        return;
    }
    analogWriteFreq(hz);
    char response[32];
    snprintf(response, sizeof(response), "PWM_FREQ,%d", hz);
    respondOK(response);
}

/**
 * Stop PWM on a pin and drive it LOW.
 */
void cmdPwmStop(int pin) {
    if (pin < 0 || pin > 28) {
        respondError("INVALID_PIN (0-28)");
        return;
    }
    const char* conflict = pinInUse(pin);
    if (conflict) {
        respondError(conflict);
        return;
    }
    pinMode(pin, OUTPUT);
    digitalWrite(pin, LOW);
    respondOK("PWM_STOPPED");
}

// =============================================================================
//                              I2C COMMANDS
// =============================================================================

/**
 * Start the I2C bus on the given pins.
 * The Pico has two I2C controllers with fixed pin options:
 *   I2C0 (Wire):  SDA = GP0, 4, 8, 12, 16, 20, 28   SCL = GP1, 5, 9, 13, 17, 21
 *   I2C1 (Wire1): SDA = GP2, 6, 10, 14, 18, 22, 26  SCL = GP3, 7, 11, 15, 19, 27
 */
void cmdI2cBegin(int sda, int scl, long hz) {
    // GP23-25 are not on the header (used by the WiFi chip on Pico W)
    if (sda < 0 || sda > 28 || scl < 0 || scl > 28 ||
        (sda >= 23 && sda <= 25) || (scl >= 23 && scl <= 25)) {
        respondError("INVALID_PIN (0-22, 26-28)");
        return;
    }

    TwoWire* bus;
    if (sda % 4 == 0 && scl % 4 == 1) {
        bus = &Wire;
    } else if (sda % 4 == 2 && scl % 4 == 3) {
        bus = &Wire1;
    } else {
        respondError("INVALID_I2C_PINS (e.g., SDA=4,SCL=5 or SDA=2,SCL=3)");
        return;
    }

    if (hz < 10000 || hz > 1000000) {
        respondError("FREQ_OUT_OF_RANGE (10000-1000000)");
        return;
    }

    const char* conflict = pinInUse(sda, false);
    if (!conflict) conflict = pinInUse(scl, false);
    if (conflict) {
        respondError(conflict);
        return;
    }

    // Pins can only be changed while the bus is stopped
    if (i2cBus != nullptr) {
        i2cBus->end();
    }

    bus->setSDA(sda);
    bus->setSCL(scl);
    bus->begin();
    bus->setClock(hz);

    i2cBus = bus;
    i2cSdaPin = sda;
    i2cSclPin = scl;

    char response[48];
    snprintf(response, sizeof(response), "I2C_STARTED,%d,%d,%ld", sda, scl, hz);
    respondOK(response);
}

void cmdI2cEnd() {
    if (i2cBus == nullptr) {
        respondError("I2C_NOT_STARTED");
        return;
    }
    i2cBus->end();
    i2cBus = nullptr;
    i2cSdaPin = -1;
    i2cSclPin = -1;
    respondOK("I2C_STOPPED");
}

/**
 * Probe every valid 7-bit address and list the ones that answer.
 */
void cmdI2cScan() {
    if (i2cBus == nullptr) {
        respondError("I2C_NOT_STARTED");
        return;
    }
    String found = "";
    for (uint8_t addr = 0x08; addr <= 0x77; addr++) {
        i2cBus->beginTransmission(addr);
        if (i2cBus->endTransmission() == 0) {
            char hex[8];
            snprintf(hex, sizeof(hex), "%s0x%02X", found.length() > 0 ? "," : "", addr);
            found += hex;
        }
    }
    respondOK(found.length() > 0 ? found.c_str() : "NONE");
}

bool parseI2cAddress(const String& text, uint8_t& addr) {
    long value;
    if (!parseNumber(text, value) || value < 0x08 || value > 0x77) {
        respondError("INVALID_ADDRESS (0x08-0x77)");
        return false;
    }
    addr = (uint8_t)value;
    return true;
}

bool parseI2cCount(const String& text, int& count) {
    long value;
    if (!parseNumber(text, value) || value < 1 || value > I2C_MAX_BYTES) {
        respondError("INVALID_COUNT (1-32)");
        return false;
    }
    count = (int)value;
    return true;
}

/**
 * Read bytes from a device and respond with "0x12,0x34,...".
 */
void i2cReadAndRespond(uint8_t addr, int count) {
    size_t received = i2cBus->requestFrom(addr, (size_t)count);
    if (received == 0) {
        respondError("NO_RESPONSE");
        return;
    }
    String data = "";
    while (i2cBus->available()) {
        char hex[8];
        snprintf(hex, sizeof(hex), "%s0x%02X", data.length() > 0 ? "," : "", i2cBus->read());
        data += hex;
    }
    respondOK(data.c_str());
}

/**
 * I2C_WRITE,<addr>,<byte>[,<byte>...]
 */
void cmdI2cWrite(const String& params) {
    if (i2cBus == nullptr) {
        respondError("I2C_NOT_STARTED");
        return;
    }
    String parts[I2C_MAX_BYTES + 1];
    int n = splitParams(params, parts, I2C_MAX_BYTES + 1);
    if (n < 0) {
        respondError("TOO_MANY_BYTES (max 32)");
        return;
    }
    if (n < 2) {
        respondError("MISSING_DATA");
        return;
    }

    uint8_t addr;
    if (!parseI2cAddress(parts[0], addr)) return;

    // Validate every byte before sending anything
    uint8_t data[I2C_MAX_BYTES];
    for (int i = 1; i < n; i++) {
        long value;
        if (!parseNumber(parts[i], value) || value < 0 || value > 255) {
            respondError("INVALID_BYTE (0-255)");
            return;
        }
        data[i - 1] = (uint8_t)value;
    }

    i2cBus->beginTransmission(addr);
    i2cBus->write(data, n - 1);
    uint8_t result = i2cBus->endTransmission();

    char response[32];
    switch (result) {
        case 0:
            snprintf(response, sizeof(response), "I2C_WRITTEN,%d", n - 1);
            respondOK(response);
            break;
        case 2:
            respondError("NACK_ADDRESS (no device at this address)");
            break;
        case 3:
            respondError("NACK_DATA (device rejected data)");
            break;
        default:
            snprintf(response, sizeof(response), "I2C_ERROR,%d", result);
            respondError(response);
            break;
    }
}

/**
 * I2C_READ,<addr>,<count>
 */
void cmdI2cRead(const String& params) {
    if (i2cBus == nullptr) {
        respondError("I2C_NOT_STARTED");
        return;
    }
    String parts[2];
    if (splitParams(params, parts, 2) != 2) {
        respondError("USAGE: I2C_READ,<addr>,<count>");
        return;
    }
    uint8_t addr;
    int count;
    if (!parseI2cAddress(parts[0], addr)) return;
    if (!parseI2cCount(parts[1], count)) return;
    i2cReadAndRespond(addr, count);
}

/**
 * I2C_READ_REG,<addr>,<reg>,<count>
 * Writes the register number, then reads (with a repeated start).
 */
void cmdI2cReadReg(const String& params) {
    if (i2cBus == nullptr) {
        respondError("I2C_NOT_STARTED");
        return;
    }
    String parts[3];
    if (splitParams(params, parts, 3) != 3) {
        respondError("USAGE: I2C_READ_REG,<addr>,<reg>,<count>");
        return;
    }
    uint8_t addr;
    int count;
    long reg;
    if (!parseI2cAddress(parts[0], addr)) return;
    if (!parseNumber(parts[1], reg) || reg < 0 || reg > 255) {
        respondError("INVALID_REGISTER (0-255)");
        return;
    }
    if (!parseI2cCount(parts[2], count)) return;

    i2cBus->beginTransmission(addr);
    i2cBus->write((uint8_t)reg);
    if (i2cBus->endTransmission(false) != 0) {
        respondError("NACK_ADDRESS (no device at this address)");
        return;
    }
    i2cReadAndRespond(addr, count);
}

// =============================================================================
//                    WIFI ACCESS POINT COMMANDS (LAB 6)
//                    Pico creates its own WiFi network
// =============================================================================

void cmdWifiAPStart(const String& ssid, const String& password) {
    if (wifiAPActive) {
        respondError("AP_ALREADY_ACTIVE");
        return;
    }
    if (password.length() > 0 && password.length() < 8) {
        respondError("PASSWORD_TOO_SHORT (min 8 chars)");
        return;
    }

    WiFi.mode(WIFI_AP);
    bool success;
    if (password.length() == 0) {
        success = WiFi.softAP(ssid.c_str());
    } else {
        success = WiFi.softAP(ssid.c_str(), password.c_str());
    }

    if (!success) {
        respondError("AP_START_FAILED");
        return;
    }

    delay(100);
    wifiAPActive = true;
    ssid.toCharArray(wifiAPSSID, sizeof(wifiAPSSID));

    IPAddress ip = WiFi.softAPIP();
    char response[80];
    snprintf(response, sizeof(response), "AP_STARTED,%s,%d.%d.%d.%d",
             wifiAPSSID, ip[0], ip[1], ip[2], ip[3]);
    respondOK(response);
}

void cmdWifiAPStop() {
    if (!wifiAPActive) {
        respondError("AP_NOT_ACTIVE");
        return;
    }

    // Stop MQTT broker first
    if (mqttBrokerActive) {
        mqttAutoPublishActive = false;
        for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
            if (mqttClients[i].client.connected()) mqttClients[i].client.stop();
            mqttClients[i].connected = false;
        }
        mqttSubCount = 0;
        if (mqttServer) { mqttServer->end(); delete mqttServer; mqttServer = nullptr; }
        mqttBrokerActive = false;
    }

    // Stop web server
    if (webServerActive) {
        webServer->end(); delete webServer; webServer = nullptr;
        webServerActive = false;
    }

    WiFi.softAPdisconnect(true);
    wifiAPActive = false;
    wifiAPSSID[0] = '\0';
    respondOK("AP_STOPPED");
}

void cmdWifiAPStatus() {
    if (!wifiAPActive) {
        respondOK("INACTIVE");
        return;
    }
    int numClients = WiFi.softAPgetStationNum();
    IPAddress ip = WiFi.softAPIP();
    char response[64];
    snprintf(response, sizeof(response), "ACTIVE,%s,%d.%d.%d.%d,%d",
             wifiAPSSID, ip[0], ip[1], ip[2], ip[3], numClients);
    respondOK(response);
}

void cmdWifiAPIP() {
    if (!wifiAPActive) {
        respondError("AP_NOT_ACTIVE");
        return;
    }
    IPAddress ip = WiFi.softAPIP();
    char response[20];
    snprintf(response, sizeof(response), "%d.%d.%d.%d", ip[0], ip[1], ip[2], ip[3]);
    respondOK(response);
}

// =============================================================================
//                    MQTT BROKER (LAB 6)
//          Lightweight broker running on the Pico - QoS 0 only
// =============================================================================

String mqttReadString(WiFiClient& c, uint32_t& bytesRead) {
    if (c.available() < 2) return "";
    uint8_t msb = c.read();
    uint8_t lsb = c.read();
    uint16_t len = (msb << 8) | lsb;
    bytesRead += 2 + len;
    String result = "";
    result.reserve(len);
    for (uint16_t i = 0; i < len; i++) {
        if (!c.available()) { delay(1); if (!c.available()) break; }
        result += (char)c.read();
    }
    return result;
}

uint32_t mqttReadRemainingLength(WiFiClient& c) {
    uint32_t value = 0, multiplier = 1;
    int count = 0;
    uint8_t b;
    do {
        if (!c.available()) { delay(1); if (!c.available()) return 0; }
        b = c.read();
        value += (b & 0x7F) * multiplier;
        multiplier *= 128;
        if (++count > 4) return 0;
    } while (b & 0x80);
    return value;
}

void mqttSkipBytes(WiFiClient& c, uint32_t count) {
    for (uint32_t i = 0; i < count; i++) {
        if (!c.available()) { delay(1); if (!c.available()) break; }
        c.read();
    }
}

bool mqttTopicMatch(const String& filter, const String& topic) {
    if (filter == "#") return true;
    if (filter == topic) return true;
    if (filter.endsWith("/#")) {
        String prefix = filter.substring(0, filter.length() - 1);
        return topic.startsWith(prefix);
    }
    return false;
}

void mqttHandleConnect(int idx) {
    WiFiClient& c = mqttClients[idx].client;
    uint32_t remainLen = mqttReadRemainingLength(c);
    uint32_t bytesRead = 0;

    String protocol = mqttReadString(c, bytesRead);     // "MQTT"
    if (c.available()) { c.read(); bytesRead++; }        // Protocol level
    if (c.available()) { c.read(); bytesRead++; }        // Connect flags
    if (c.available()) { c.read(); bytesRead++; }        // Keep alive MSB
    if (c.available()) { c.read(); bytesRead++; }        // Keep alive LSB

    String clientId = mqttReadString(c, bytesRead);

    if (bytesRead < remainLen) mqttSkipBytes(c, remainLen - bytesRead);

    mqttClients[idx].connected = true;
    mqttClients[idx].clientId = clientId;

    uint8_t connack[] = {0x20, 0x02, 0x00, 0x00};
    c.write(connack, 4);
    c.flush();
}

void mqttHandleSubscribe(int idx) {
    WiFiClient& c = mqttClients[idx].client;
    uint32_t remainLen = mqttReadRemainingLength(c);
    uint32_t bytesRead = 0;

    uint8_t pidHigh = c.read(); bytesRead++;
    uint8_t pidLow = c.read();  bytesRead++;

    int topicCount = 0;
    while (bytesRead < remainLen) {
        String topic = mqttReadString(c, bytesRead);
        uint8_t qos = c.read(); bytesRead++;
        topicCount++;

        if (topic.length() > 0 && mqttSubCount < MAX_MQTT_SUBS) {
            bool found = false;
            for (int i = 0; i < mqttSubCount; i++) {
                if (mqttSubs[i].clientIdx == idx && mqttSubs[i].topic == topic) {
                    found = true; break;
                }
            }
            if (!found) {
                mqttSubs[mqttSubCount].topic = topic;
                mqttSubs[mqttSubCount].clientIdx = idx;
                mqttSubCount++;
            }
        }
    }

    // SUBACK
    c.write((uint8_t)0x90);
    c.write((uint8_t)(2 + topicCount));
    c.write(pidHigh);
    c.write(pidLow);
    for (int i = 0; i < topicCount; i++) c.write((uint8_t)0x00);
    c.flush();
}

void mqttPublishToSubscribers(const String& topic, const String& payload) {
    if (!mqttBrokerActive) return;

    uint16_t topicLen = topic.length();
    uint16_t payloadLen = payload.length();
    uint32_t remainLen = 2 + topicLen + payloadLen;

    uint8_t header[5];
    int headerLen = 0;
    header[headerLen++] = 0x30;
    uint32_t x = remainLen;
    do {
        uint8_t b = x % 128;
        x /= 128;
        if (x > 0) b |= 0x80;
        header[headerLen++] = b;
    } while (x > 0);

    for (int i = 0; i < mqttSubCount; i++) {
        if (mqttTopicMatch(mqttSubs[i].topic, topic)) {
            int idx = mqttSubs[i].clientIdx;
            if (idx >= 0 && idx < MAX_MQTT_CLIENTS &&
                mqttClients[idx].connected && mqttClients[idx].client.connected()) {
                WiFiClient& cl = mqttClients[idx].client;
                cl.write(header, headerLen);
                cl.write((uint8_t)(topicLen >> 8));
                cl.write((uint8_t)(topicLen & 0xFF));
                cl.write((const uint8_t*)topic.c_str(), topicLen);
                cl.write((const uint8_t*)payload.c_str(), payloadLen);
                cl.flush();
            }
        }
    }
}

void handleMqttBroker() {
    if (!mqttBrokerActive || mqttServer == nullptr) return;

    // Accept new MQTT connections
    WiFiClient newClient = mqttServer->accept();
    if (newClient) {
        int slot = -1;
        for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
            if (!mqttClients[i].client.connected()) {
                mqttClients[i].connected = false;
                slot = i; break;
            }
        }
        if (slot >= 0) {
            mqttClients[slot].client = newClient;
            mqttClients[slot].connected = false;
            mqttClients[slot].clientId = "";
        } else {
            newClient.stop();
        }
    }

    // Clean up disconnected clients
    for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
        if (mqttClients[i].connected && !mqttClients[i].client.connected()) {
            mqttClients[i].connected = false;
            mqttClients[i].clientId = "";
            for (int j = mqttSubCount - 1; j >= 0; j--) {
                if (mqttSubs[j].clientIdx == i) {
                    mqttSubs[j] = mqttSubs[mqttSubCount - 1];
                    mqttSubCount--;
                }
            }
        }
    }

    // Process incoming MQTT packets
    for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
        if (!mqttClients[i].client.connected()) continue;

        while (mqttClients[i].client.available()) {
            uint8_t byte1 = mqttClients[i].client.read();
            uint8_t type = (byte1 >> 4) & 0x0F;

            switch (type) {
                case 1:  // CONNECT
                    mqttHandleConnect(i);
                    break;
                case 3: { // PUBLISH (client -> broker -> subscribers)
                    uint32_t len = mqttReadRemainingLength(mqttClients[i].client);
                    uint32_t bytesRead = 0;
                    String t = mqttReadString(mqttClients[i].client, bytesRead);
                    String p = "";
                    while (bytesRead < len) {
                        if (mqttClients[i].client.available()) {
                            p += (char)mqttClients[i].client.read();
                            bytesRead++;
                        } else { delay(1); }
                    }
                    mqttPublishToSubscribers(t, p);
                    break;
                }
                case 8:  // SUBSCRIBE
                    mqttHandleSubscribe(i);
                    break;
                case 10: { // UNSUBSCRIBE
                    uint32_t len = mqttReadRemainingLength(mqttClients[i].client);
                    uint32_t bytesRead = 0;
                    uint8_t pidH = mqttClients[i].client.read(); bytesRead++;
                    uint8_t pidL = mqttClients[i].client.read(); bytesRead++;
                    while (bytesRead < len) {
                        String t = mqttReadString(mqttClients[i].client, bytesRead);
                        for (int j = mqttSubCount - 1; j >= 0; j--) {
                            if (mqttSubs[j].clientIdx == i && mqttSubs[j].topic == t) {
                                mqttSubs[j] = mqttSubs[mqttSubCount - 1];
                                mqttSubCount--;
                            }
                        }
                    }
                    uint8_t unsuback[] = {0xB0, 0x02, pidH, pidL};
                    mqttClients[i].client.write(unsuback, 4);
                    mqttClients[i].client.flush();
                    break;
                }
                case 12: // PINGREQ
                    mqttReadRemainingLength(mqttClients[i].client);
                    { uint8_t pr[] = {0xD0, 0x00}; mqttClients[i].client.write(pr, 2); mqttClients[i].client.flush(); }
                    break;
                case 14: // DISCONNECT
                    mqttReadRemainingLength(mqttClients[i].client);
                    mqttClients[i].client.stop();
                    mqttClients[i].connected = false;
                    break;
                default: {
                    uint32_t len = mqttReadRemainingLength(mqttClients[i].client);
                    mqttSkipBytes(mqttClients[i].client, len);
                    break;
                }
            }
        }
    }

    // Auto-publish sensor data to MQTT topics
    if (mqttAutoPublishActive && dhtAttached) {
        unsigned long now = millis();
        if (now - lastMqttAutoPublish >= mqttAutoInterval) {
            uint8_t data[5];
            if (dht11ReadRaw(data)) {
                float humid = data[0] + (data[1] & 0x0F) * 0.1;
                float temp = data[2] + (data[3] & 0x0F) * 0.1;
                if (data[3] & 0x80) temp = -temp;

                char msg[16];
                snprintf(msg, sizeof(msg), "%.1f", temp);
                mqttPublishToSubscribers("eecs1021/temperature", String(msg));
                snprintf(msg, sizeof(msg), "%.1f", humid);
                mqttPublishToSubscribers("eecs1021/humidity", String(msg));

                cachedWebTemp = temp;
                cachedWebHumid = humid;
                lastWebDhtReadTime = now;
            }
            lastMqttAutoPublish = now;
        }
    }
}

// MQTT serial command handlers

void cmdMqttStart() {
    if (!wifiAPActive) { respondError("WIFI_AP_NOT_ACTIVE"); return; }
    if (mqttBrokerActive) { respondError("MQTT_ALREADY_RUNNING"); return; }

    mqttServer = new WiFiServer(MQTT_PORT);
    mqttServer->begin();
    mqttBrokerActive = true;
    for (int i = 0; i < MAX_MQTT_CLIENTS; i++) mqttClients[i].connected = false;
    mqttSubCount = 0;
    respondOK("MQTT_STARTED");
}

void cmdMqttStop() {
    if (!mqttBrokerActive) { respondError("MQTT_NOT_RUNNING"); return; }
    mqttAutoPublishActive = false;
    for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
        if (mqttClients[i].client.connected()) mqttClients[i].client.stop();
        mqttClients[i].connected = false;
    }
    mqttSubCount = 0;
    mqttServer->end(); delete mqttServer; mqttServer = nullptr;
    mqttBrokerActive = false;
    respondOK("MQTT_STOPPED");
}

void cmdMqttPublish(const String& topic, const String& message) {
    if (!mqttBrokerActive) { respondError("MQTT_NOT_RUNNING"); return; }
    mqttPublishToSubscribers(topic, message);
    respondOK("PUBLISHED");
}

void cmdMqttAutoStart(int intervalMs) {
    if (!mqttBrokerActive) { respondError("MQTT_NOT_RUNNING"); return; }
    if (!dhtAttached) { respondError("NO_DHT_ATTACHED"); return; }
    if (intervalMs < 2000) { respondError("INTERVAL_TOO_SHORT (min 2000ms)"); return; }
    mqttAutoInterval = intervalMs;
    mqttAutoPublishActive = true;
    lastMqttAutoPublish = 0;
    char response[32];
    snprintf(response, sizeof(response), "AUTO_PUBLISH,%d", intervalMs);
    respondOK(response);
}

void cmdMqttAutoStop() {
    mqttAutoPublishActive = false;
    respondOK("AUTO_PUBLISH_STOPPED");
}

void cmdMqttStatus() {
    if (!mqttBrokerActive) { respondOK("STOPPED"); return; }
    int clientCount = 0;
    for (int i = 0; i < MAX_MQTT_CLIENTS; i++) {
        if (mqttClients[i].connected && mqttClients[i].client.connected()) clientCount++;
    }
    char response[64];
    snprintf(response, sizeof(response), "RUNNING,%d,%d,%s",
             clientCount, mqttSubCount, mqttAutoPublishActive ? "AUTO_ON" : "AUTO_OFF");
    respondOK(response);
}

// =============================================================================
//                    WEB SERVER COMMANDS (LAB 6)
// =============================================================================

void cmdWebStart() {
    if (!wifiAPActive) {
        respondError("WIFI_AP_NOT_ACTIVE");
        return;
    }
    if (webServerActive) {
        respondError("WEB_ALREADY_RUNNING");
        return;
    }

    webServer = new WiFiServer(80);
    webServer->begin();
    webServerActive = true;

    IPAddress ip = WiFi.softAPIP();
    char response[40];
    snprintf(response, sizeof(response), "WEB_STARTED,%d.%d.%d.%d", ip[0], ip[1], ip[2], ip[3]);
    respondOK(response);
}

void cmdWebStop() {
    if (!webServerActive || webServer == nullptr) {
        respondError("WEB_NOT_RUNNING");
        return;
    }
    webServer->end(); delete webServer; webServer = nullptr;
    webServerActive = false;
    respondOK("WEB_STOPPED");
}

/**
 * WEB_TITLE,<text> - Set the heading of the custom page
 */
void cmdWebTitle(const String& title) {
    if (title.length() == 0) {
        respondError("MISSING_TITLE");
        return;
    }
    webTitle = title;
    webCustomPage = true;
    respondOK();
}

/**
 * WEB_SET,<label>,<value> - Add a row to the custom page, or update it if the label exists
 */
void cmdWebSet(const String& label, const String& value) {
    if (label.length() == 0) {
        respondError("MISSING_LABEL");
        return;
    }
    webCustomPage = true;
    for (int i = 0; i < webFieldCount; i++) {
        if (webLabels[i] == label) {
            webValues[i] = value;
            respondOK();
            return;
        }
    }
    if (webFieldCount >= MAX_WEB_FIELDS) {
        respondError("TOO_MANY_FIELDS (max 16)");
        return;
    }
    webLabels[webFieldCount] = label;
    webValues[webFieldCount] = value;
    webFieldCount++;
    respondOK();
}

/**
 * WEB_CLEAR - Remove all custom rows and go back to the weather dashboard
 */
void cmdWebClear() {
    for (int i = 0; i < webFieldCount; i++) {
        webLabels[i] = "";
        webValues[i] = "";
    }
    webFieldCount = 0;
    webTitle = DEFAULT_WEB_TITLE;
    webCustomPage = false;
    respondOK("WEB_CLEARED");
}

/**
 * WEB_REFRESH,<seconds> - How often the phone reloads the page
 */
void cmdWebRefresh(int seconds) {
    if (seconds < 1 || seconds > 60) {
        respondError("REFRESH_OUT_OF_RANGE (1-60)");
        return;
    }
    webRefreshSeconds = seconds;
    char response[32];
    snprintf(response, sizeof(response), "WEB_REFRESH,%d", seconds);
    respondOK(response);
}

/**
 * Make text safe to put inside HTML (so "x < 5" shows as text, not as a tag)
 */
String htmlEscape(const String& text) {
    String out;
    out.reserve(text.length());
    for (unsigned int i = 0; i < text.length(); i++) {
        char c = text[i];
        if (c == '&') out += "&amp;";
        else if (c == '<') out += "&lt;";
        else if (c == '>') out += "&gt;";
        else if (c == '"') out += "&quot;";
        else if (c == '\'') out += "&#39;";
        else out += c;
    }
    return out;
}

/**
 * Plain page with the title and a table of the label/value rows sent from Java
 */
void sendCustomPage(WiFiClient& client) {
    client.println("HTTP/1.1 200 OK");
    client.println("Content-Type: text/html");
    client.println("Connection: close");
    client.println();

    client.print("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
    client.print("<meta name='viewport' content='width=device-width,initial-scale=1'>");
    client.print("<meta http-equiv='refresh' content='" + String(webRefreshSeconds) + "'>");
    client.print("<title>" + htmlEscape(webTitle) + "</title></head><body>");
    client.print("<h1>" + htmlEscape(webTitle) + "</h1>");

    if (webFieldCount == 0) {
        client.print("<p>No data yet.</p>");
    } else {
        client.print("<table border='1' cellpadding='6'>");
        for (int i = 0; i < webFieldCount; i++) {
            client.print("<tr><td><b>" + htmlEscape(webLabels[i]) + "</b></td><td>"
                         + htmlEscape(webValues[i]) + "</td></tr>");
        }
        client.print("</table>");
    }

    client.print("</body></html>");
}

void handleWebClients() {
    if (!webServerActive || webServer == nullptr) return;

    WiFiClient client = webServer->accept();
    if (!client) return;

    unsigned long timeout = millis();
    while (!client.available() && (millis() - timeout) < 2000) { delay(1); }
    if (!client.available()) { client.stop(); return; }

    while (client.available()) { client.readStringUntil('\n'); }

    if (webCustomPage) {
        sendCustomPage(client);
        delay(10);
        client.stop();
        return;
    }

    if (dhtAttached) {
        unsigned long now = millis();
        if (isnan(cachedWebTemp) || (now - lastWebDhtReadTime) > 2000) {
            uint8_t data[5];
            if (dht11ReadRaw(data)) {
                cachedWebHumid = data[0] + (data[1] & 0x0F) * 0.1;
                cachedWebTemp = data[2] + (data[3] & 0x0F) * 0.1;
                if (data[3] & 0x80) cachedWebTemp = -cachedWebTemp;
                lastWebDhtReadTime = now;
            }
        }
    }

    char tempStr[10] = "N/A";
    char humidStr[10] = "N/A";
    if (!isnan(cachedWebTemp)) snprintf(tempStr, sizeof(tempStr), "%.1f", cachedWebTemp);
    if (!isnan(cachedWebHumid)) snprintf(humidStr, sizeof(humidStr), "%.1f", cachedWebHumid);

    client.println("HTTP/1.1 200 OK");
    client.println("Content-Type: text/html");
    client.println("Connection: close");
    client.println();

    client.print("<!DOCTYPE html><html><head>");
    client.print("<meta charset='UTF-8'>");
    client.print("<meta name='viewport' content='width=device-width,initial-scale=1'>");
    client.print("<meta http-equiv='refresh' content='" + String(webRefreshSeconds) + "'>");
    client.print("<title>IoT Weather Station</title>");
    client.print("<style>");
    client.print("body{font-family:Arial,sans-serif;max-width:400px;margin:40px auto;padding:20px;color:#333}");
    client.print("h1{text-align:center;margin-bottom:4px}");
    client.print("p.sub{text-align:center;color:#888;font-size:.85em;margin-bottom:24px}");
    client.print(".reading{border:1px solid #ddd;border-radius:10px;padding:20px;margin:12px 0;text-align:center}");
    client.print(".label{font-size:.8em;color:#888;text-transform:uppercase;letter-spacing:1px}");
    client.print(".value{font-size:2.4em;font-weight:bold;margin:6px 0}");
    client.print(".temp .value{color:#e74c3c} .humid .value{color:#2ecc71}");
    client.print("footer{text-align:center;color:#aaa;font-size:.75em;margin-top:24px}");
    client.print("</style></head><body>");

    client.print("<h1>IoT Weather Station</h1>");
    client.print("<p class='sub'>EECS 1021 &mdash; Pico 2 W</p>");

    client.print("<div class='reading temp'>");
    client.print("<div class='label'>Temperature</div>");
    client.print("<div class='value'>"); client.print(tempStr); client.print(" &deg;C</div></div>");

    client.print("<div class='reading humid'>");
    client.print("<div class='label'>Humidity</div>");
    client.print("<div class='value'>"); client.print(humidStr); client.print(" %</div></div>");

    client.print("<footer>Auto-refreshes every " + String(webRefreshSeconds) + " seconds</footer>");
    client.print("</body></html>");

    delay(10);
    client.stop();
}

// =============================================================================
//                    HARDWARE TIMER CALLBACKS
// =============================================================================

/**
 * General-purpose timer callback - executes the specified action
 * Actions can be: TOGGLE, ON, OFF, or NONE
 * This makes the timer's behavior EXPLICIT for students
 */
bool timerCallback(struct repeating_timer *t) {
    switch (timerAction) {
        case 0:  // TOGGLE
            timerLedState = !timerLedState;
            digitalWrite(LED_BUILTIN, timerLedState ? HIGH : LOW);
            break;
        case 1:  // ON
            digitalWrite(LED_BUILTIN, HIGH);
            timerLedState = true;
            break;
        case 2:  // OFF
            digitalWrite(LED_BUILTIN, LOW);
            timerLedState = false;
            break;
        case 3:  // NONE (just timing, no LED action)
            // Do nothing - could be used for timing other operations
            break;
    }
    return true;  // Keep repeating
}

/**
 * Parse action string to action code
 */
int parseAction(const String& action) {
    if (action == "TOGGLE") return 0;
    if (action == "ON") return 1;
    if (action == "OFF") return 2;
    if (action == "NONE") return 3;
    return -1;  // Invalid
}

/**
 * Get action name from code
 */
const char* getActionName(int action) {
    switch (action) {
        case 0: return "TOGGLE";
        case 1: return "ON";
        case 2: return "OFF";
        case 3: return "NONE";
        default: return "UNKNOWN";
    }
}

/**
 * Start hardware timer with specified interval and action
 * Actions: TOGGLE (default), ON, OFF, NONE
 * This makes the timer's behavior explicit for students
 */
void cmdTimerStart(int intervalMs, const String& actionStr) {
    // Stop existing timer if running
    if (timerActive) {
        cancel_repeating_timer(&hardwareTimer);
        timerActive = false;
    }
    
    // Validate interval
    if (intervalMs < 10 || intervalMs > 10000) {
        respondError("INTERVAL_OUT_OF_RANGE (10-10000)");
        return;
    }
    
    // Parse and validate action
    int action = parseAction(actionStr);
    if (action < 0) {
        respondError("INVALID_ACTION (TOGGLE, ON, OFF, NONE)");
        return;
    }
    
    // Disable software blink mode
    blinkMode = false;
    
    // Set parameters
    timerInterval = intervalMs;
    timerAction = action;
    
    // Start the timer with our general callback
    bool success = add_repeating_timer_ms(intervalMs, timerCallback, NULL, &hardwareTimer);
    
    if (success) {
        timerActive = true;
        char response[64];
        snprintf(response, sizeof(response), "TIMER_STARTED,%d,%s", 
                intervalMs, getActionName(action));
        respondOK(response);
    } else {
        respondError("TIMER_START_FAILED");
    }
}

/**
 * Change timer action while running
 */
void cmdTimerAction(const String& actionStr) {
    if (!timerActive) {
        respondError("NO_TIMER_RUNNING");
        return;
    }
    
    int action = parseAction(actionStr);
    if (action < 0) {
        respondError("INVALID_ACTION (TOGGLE, ON, OFF, NONE)");
        return;
    }
    
    timerAction = action;
    char response[32];
    snprintf(response, sizeof(response), "ACTION_CHANGED,%s", getActionName(action));
    respondOK(response);
}

/**
 * Change timer interval while running
 * Useful for creating dynamic patterns
 */
void cmdTimerInterval(int intervalMs) {
    if (!timerActive) {
        respondError("NO_TIMER_RUNNING");
        return;
    }
    
    if (intervalMs < 10 || intervalMs > 10000) {
        respondError("INTERVAL_OUT_OF_RANGE (10-10000)");
        return;
    }
    
    // Stop current timer
    cancel_repeating_timer(&hardwareTimer);
    
    // Start new timer with updated interval
    timerInterval = intervalMs;
    bool success = add_repeating_timer_ms(intervalMs, timerCallback, NULL, &hardwareTimer);
    
    if (success) {
        char response[32];
        snprintf(response, sizeof(response), "INTERVAL_CHANGED,%d", intervalMs);
        respondOK(response);
    } else {
        timerActive = false;
        respondError("INTERVAL_CHANGE_FAILED");
    }
}

/**
 * Stop hardware timer
 */
void cmdTimerStop() {
    if (timerActive) {
        cancel_repeating_timer(&hardwareTimer);
        timerActive = false;
        digitalWrite(LED_BUILTIN, LOW);
        ledState = false;
        respondOK("TIMER_STOPPED");
    } else {
        respondError("NO_TIMER_RUNNING");
    }
}

/**
 * Get timer status
 */
void cmdTimerStatus() {
    if (timerActive) {
        char response[64];
        snprintf(response, sizeof(response), "RUNNING,%d,%s", 
                timerInterval, getActionName(timerAction));
        respondOK(response);
    } else {
        respondOK("STOPPED");
    }
}

// =============================================================================
//                         COMMAND PARSER
// =============================================================================

/**
 * Parse and execute a command string
 */
void processCommand(String cmd) {
    cmd.trim();
    String originalCmd = cmd;  // Preserve original case for WiFi credentials
    cmd.toUpperCase();

    if (cmd.length() == 0) return;

    // Simple commands (no parameters)
    if (cmd == "LED_ON") { cmdLedOn(); return; }
    if (cmd == "LED_OFF") { cmdLedOff(); return; }
    if (cmd == "LED_TOGGLE") { cmdLedToggle(); return; }
    if (cmd == "LED_STATE") { cmdLedState(); return; }
    if (cmd == "TIMER_STOP") { cmdTimerStop(); return; }
    if (cmd == "TIMER_STATUS") { cmdTimerStatus(); return; }
    if (cmd == "SERVO_READ") { cmdServoRead(); return; }
    if (cmd == "SERVO_DETACH") { cmdServoDetach(); return; }
    if (cmd == "DHT_READ") { cmdDhtRead(); return; }
    if (cmd == "DHT_TEMP") { cmdDhtTemp(); return; }
    if (cmd == "DHT_HUMIDITY") { cmdDhtHumidity(); return; }
    if (cmd == "DHT_DETACH") { cmdDhtDetach(); return; }
    if (cmd == "I2C_BEGIN") { cmdI2cBegin(4, 5, 100000); return; }
    if (cmd == "I2C_SCAN") { cmdI2cScan(); return; }
    if (cmd == "I2C_END") { cmdI2cEnd(); return; }
    if (cmd == "WIFI_AP_STOP") { cmdWifiAPStop(); return; }
    if (cmd == "WIFI_AP_STATUS") { cmdWifiAPStatus(); return; }
    if (cmd == "WIFI_AP_IP") { cmdWifiAPIP(); return; }
    if (cmd == "WEB_START") { cmdWebStart(); return; }
    if (cmd == "WEB_STOP") { cmdWebStop(); return; }
    if (cmd == "WEB_CLEAR") { cmdWebClear(); return; }
    if (cmd == "MQTT_START") { cmdMqttStart(); return; }
    if (cmd == "MQTT_STOP") { cmdMqttStop(); return; }
    if (cmd == "MQTT_STATUS") { cmdMqttStatus(); return; }
    if (cmd == "MQTT_AUTO_STOP") { cmdMqttAutoStop(); return; }
    if (cmd == "PING") { cmdPing(); return; }
    if (cmd == "INFO") { cmdInfo(); return; }
    if (cmd == "HELP") { cmdHelp(); return; }

    // Commands with parameters (comma-separated)
    int commaIndex = cmd.indexOf(',');

    if (commaIndex > 0) {
        String command = cmd.substring(0, commaIndex);
        String param1 = cmd.substring(commaIndex + 1);

        // LED_BLINK,<delay>
        if (command == "LED_BLINK") {
            int delayMs = param1.toInt();
            cmdLedBlink(delayMs);
            return;
        }

        // GPIO_HIGH,<pin>
        if (command == "GPIO_HIGH") {
            int pin = param1.toInt();
            cmdGpioHigh(pin);
            return;
        }

        // GPIO_LOW,<pin>
        if (command == "GPIO_LOW") {
            int pin = param1.toInt();
            cmdGpioLow(pin);
            return;
        }

        // GPIO_READ,<pin>
        if (command == "GPIO_READ") {
            int pin = param1.toInt();
            cmdGpioRead(pin);
            return;
        }

        // GPIO_MODE,<pin>,<mode>
        if (command == "GPIO_MODE") {
            int secondComma = param1.indexOf(',');
            if (secondComma > 0) {
                int pin = param1.substring(0, secondComma).toInt();
                String mode = param1.substring(secondComma + 1);
                cmdGpioMode(pin, mode);
                return;
            }
        }

        // ANALOG_READ,<pin>
        if (command == "ANALOG_READ") {
            cmdAnalogRead(param1.toInt());
            return;
        }

        // PWM_WRITE,<pin>,<duty>
        if (command == "PWM_WRITE") {
            int secondComma = param1.indexOf(',');
            if (secondComma > 0) {
                int pin = param1.substring(0, secondComma).toInt();
                int duty = param1.substring(secondComma + 1).toInt();
                cmdPwmWrite(pin, duty);
            } else {
                respondError("USAGE: PWM_WRITE,<pin>,<duty>");
            }
            return;
        }

        // PWM_FREQ,<hz>
        if (command == "PWM_FREQ") {
            cmdPwmFreq(param1.toInt());
            return;
        }

        // PWM_STOP,<pin>
        if (command == "PWM_STOP") {
            cmdPwmStop(param1.toInt());
            return;
        }

        // I2C_BEGIN,<sda>,<scl>[,<hz>]
        if (command == "I2C_BEGIN") {
            String parts[3];
            int n = splitParams(param1, parts, 3);
            if (n == 2 || n == 3) {
                long hz = (n == 3) ? parts[2].toInt() : 100000;
                cmdI2cBegin(parts[0].toInt(), parts[1].toInt(), hz);
            } else {
                respondError("USAGE: I2C_BEGIN,<sda>,<scl>[,<hz>]");
            }
            return;
        }

        // I2C_WRITE,<addr>,<byte>[,<byte>...]
        if (command == "I2C_WRITE") {
            cmdI2cWrite(param1);
            return;
        }

        // I2C_READ,<addr>,<count>
        if (command == "I2C_READ") {
            cmdI2cRead(param1);
            return;
        }

        // I2C_READ_REG,<addr>,<reg>,<count>
        if (command == "I2C_READ_REG") {
            cmdI2cReadReg(param1);
            return;
        }

        // TIMER_START,<interval>,<action>
        if (command == "TIMER_START") {
            int secondComma = param1.indexOf(',');
            if (secondComma > 0) {
                int intervalMs = param1.substring(0, secondComma).toInt();
                String action = param1.substring(secondComma + 1);
                cmdTimerStart(intervalMs, action);
            } else {
                // Default to TOGGLE if no action specified
                int intervalMs = param1.toInt();
                cmdTimerStart(intervalMs, "TOGGLE");
            }
            return;
        }

        // TIMER_INTERVAL,<interval>
        if (command == "TIMER_INTERVAL") {
            int intervalMs = param1.toInt();
            cmdTimerInterval(intervalMs);
            return;
        }

        // TIMER_ACTION,<action>
        if (command == "TIMER_ACTION") {
            cmdTimerAction(param1);
            return;
        }

        // SERVO_ATTACH,<pin>
        if (command == "SERVO_ATTACH") {
            int pin = param1.toInt();
            cmdServoAttach(pin);
            return;
        }

        // SERVO_WRITE,<angle>
        if (command == "SERVO_WRITE") {
            int angle = param1.toInt();
            cmdServoWrite(angle);
            return;
        }

        // DHT_ATTACH,<pin>
        if (command == "DHT_ATTACH") {
            int pin = param1.toInt();
            cmdDhtAttach(pin);
            return;
        }

        // WIFI_AP_START,<ssid>,<password> - uses original case for credentials
        if (command == "WIFI_AP_START") {
            String origParams = originalCmd.substring(originalCmd.indexOf(',') + 1);
            int secondComma = origParams.indexOf(',');
            if (secondComma > 0) {
                String ssid = origParams.substring(0, secondComma);
                String password = origParams.substring(secondComma + 1);
                cmdWifiAPStart(ssid, password);
            } else {
                // Open network (no password)
                cmdWifiAPStart(origParams, "");
            }
            return;
        }

        // WEB_TITLE,<text> - preserve case
        if (command == "WEB_TITLE") {
            cmdWebTitle(originalCmd.substring(originalCmd.indexOf(',') + 1));
            return;
        }

        // WEB_SET,<label>,<value> - preserve case; the value may contain commas
        if (command == "WEB_SET") {
            String origAfterCmd = originalCmd.substring(originalCmd.indexOf(',') + 1);
            int secondComma = origAfterCmd.indexOf(',');
            if (secondComma >= 0) {
                cmdWebSet(origAfterCmd.substring(0, secondComma), origAfterCmd.substring(secondComma + 1));
            } else {
                respondError("USAGE: WEB_SET,<label>,<value>");
            }
            return;
        }

        // WEB_REFRESH,<seconds>
        if (command == "WEB_REFRESH") {
            cmdWebRefresh(param1.toInt());
            return;
        }

        // MQTT_PUBLISH,<topic>,<message> - preserve case for topic and message
        if (command == "MQTT_PUBLISH") {
            String origAfterCmd = originalCmd.substring(originalCmd.indexOf(',') + 1);
            int secondComma = origAfterCmd.indexOf(',');
            if (secondComma > 0) {
                String topic = origAfterCmd.substring(0, secondComma);
                String message = origAfterCmd.substring(secondComma + 1);
                cmdMqttPublish(topic, message);
            } else {
                respondError("MISSING_MESSAGE");
            }
            return;
        }

        // MQTT_AUTO_START,<interval_ms>
        if (command == "MQTT_AUTO_START") {
            int intervalMs = param1.toInt();
            cmdMqttAutoStart(intervalMs);
            return;
        }
    }

    // Unknown command
    respondError("UNKNOWN_COMMAND");
}

// =============================================================================
//                              MAIN PROGRAM
// =============================================================================

void setup() {
    // Initialize LED pin (works for both Pico and Pico W!)
    pinMode(LED_BUILTIN, OUTPUT);
    digitalWrite(LED_BUILTIN, LOW);

    // Use the full 12-bit ADC range (0-4095) for ANALOG_READ
    analogReadResolution(12);

    // Initialize serial
    Serial.begin(SERIAL_BAUD);

    // Wait for serial connection
    while (!Serial) {
        delay(10);
    }

    // Ready signal
    Serial.println("READY:EECS1021_PICO_BRIDGE");
    Serial.flush();
}

void loop() {
    // Handle blinking mode (non-blocking so serial commands are answered
    // immediately, even with long blink delays)
    if (blinkMode && (millis() - lastBlinkToggle) >= (unsigned long)blinkDelay) {
        ledState = !ledState;
        digitalWrite(LED_BUILTIN, ledState ? HIGH : LOW);
        lastBlinkToggle = millis();
    }

    // Check for incoming serial data
    while (Serial.available() > 0) {
        char c = Serial.read();

        if (c == '\n' || c == '\r') {
            if (inputBuffer.length() > 0) {
                processCommand(inputBuffer);
                inputBuffer = "";
            }
        } else if (inputBuffer.length() < COMMAND_BUFFER) {
            inputBuffer += c;
        }
    }

    // Handle web server clients
    handleWebClients();

    // Handle MQTT broker clients and auto-publish
    handleMqttBroker();

    // Small delay to prevent busy-waiting
    delay(1);
}
