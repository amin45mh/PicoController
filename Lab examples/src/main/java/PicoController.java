import com.fazecast.jSerialComm.SerialPort;
import java.io.*;

/**
 * =============================================================================
 *                    EECS 1021 - Pico Controller Library
 *                  Control your Raspberry Pi Pico from Java!
 * =============================================================================
 *
 * This library allows you to control a Raspberry Pi Pico / Pico W from your
 * Java program. The Pico must have the pico_serial_bridge_V3.0.ino firmware uploaded.
 *
 * COMPATIBILITY:
 * --------------
 * Works with both Pico and Pico W boards automatically!
 * (WiFi, web server and MQTT methods require a Pico W / Pico 2 W.)
 *
 * AVAILABLE METHODS (firmware command in brackets):
 * -------------------------------------------------
 *   Connection: connect(), connect(port), disconnect(), isConnected(), listPorts()
 *   LED:        ledOn() [LED_ON], ledOff() [LED_OFF], ledToggle() [LED_TOGGLE],
 *               ledBlink(ms) [LED_BLINK], getLedState() [LED_STATE]
 *   Timer:      timerStart(ms, action) [TIMER_START], timerStop() [TIMER_STOP],
 *               timerSetInterval(ms) [TIMER_INTERVAL], timerSetAction(action) [TIMER_ACTION],
 *               timerStatus() [TIMER_STATUS], isTimerRunning(), getTimerInterval(), getTimerAction()
 *   GPIO:       setPinOutput(pin), setPinInput(pin), setPinInputPullup(pin) [GPIO_MODE],
 *               digitalWrite(pin, high) [GPIO_HIGH / GPIO_LOW], digitalRead(pin) [GPIO_READ]
 *   Analog:     analogRead(pin) [ANALOG_READ], analogReadVoltage(pin)
 *   PWM:        pwmWrite(pin, duty) [PWM_WRITE], pwmSetFrequency(hz) [PWM_FREQ],
 *               pwmStop(pin) [PWM_STOP]
 *   I2C:        i2cBegin(), i2cBegin(sda, scl), i2cBegin(sda, scl, hz) [I2C_BEGIN],
 *               i2cScan() [I2C_SCAN], i2cWrite(addr, bytes...) [I2C_WRITE],
 *               i2cWriteRegister(addr, reg, value) [I2C_WRITE], i2cRead(addr, count) [I2C_READ],
 *               i2cReadRegister(addr, reg, count) [I2C_READ_REG], i2cEnd() [I2C_END]
 *   Servo:      servoAttach(pin) [SERVO_ATTACH], servoWrite(angle) [SERVO_WRITE],
 *               servoRead() [SERVO_READ], servoDetach() [SERVO_DETACH],
 *               servoSmoothMove(angle, stepDelay), servoSweep(start, end, stepDelay)
 *   DHT11:      dhtAttach(pin) [DHT_ATTACH], dhtRead() [DHT_READ], dhtGetTemperature() [DHT_TEMP],
 *               dhtGetHumidity() [DHT_HUMIDITY], dhtDetach() [DHT_DETACH]
 *   WiFi AP:    wifiAPStart(ssid, pass) [WIFI_AP_START], wifiAPStop() [WIFI_AP_STOP],
 *               wifiAPStatus() [WIFI_AP_STATUS], wifiAPGetIP() [WIFI_AP_IP]
 *   Web:        webServerStart() [WEB_START], webServerStop() [WEB_STOP],
 *               webSetTitle(text) [WEB_TITLE], webSet(label, value) [WEB_SET],
 *               webClear() [WEB_CLEAR], webSetRefresh(sec) [WEB_REFRESH]
 *   MQTT:       mqttStart() [MQTT_START], mqttStop() [MQTT_STOP], mqttStatus() [MQTT_STATUS],
 *               mqttPublish(topic, msg) [MQTT_PUBLISH], mqttAutoStart(ms) [MQTT_AUTO_START],
 *               mqttAutoStop() [MQTT_AUTO_STOP]
 *   Utility:    ping() [PING], getInfo() [INFO], getHelp() [HELP], sleep(ms)
 *
 * QUICK START EXAMPLE:
 * --------------------
 *     PicoController pico = new PicoController();
 *     pico.connect();           // Connect to the Pico
 *     pico.ledOn();             // Turn on the LED
 *     pico.sleep(1000);         // Wait 1 second
 *     pico.ledOff();            // Turn off the LED
 *     pico.disconnect();        // Disconnect when done
 *
 * @author Navid Mohaghegh, Amin Mohammadi
 * @version 3.0
 */
public class PicoController {

    // =========================================================================
    //                          INSTANCE VARIABLES
    // =========================================================================

    private SerialPort serialPort;          // The serial connection to the Pico
    private PrintWriter writer;              // For sending commands
    private BufferedReader reader;           // For reading responses
    private boolean connected = false;       // Are we currently connected?
    private boolean debugMode = false;       // Print debug messages?

    // Serial communication settings
    private static final int BAUD_RATE = 115200;
    private static final int TIMEOUT_MS = 2000;
    private static final int LONG_TIMEOUT_MS = 10000;
    private static final int MAX_COMMAND_LENGTH = 256;  // Must match COMMAND_BUFFER in firmware

    // Analog input settings (12-bit ADC, 3.3V reference)
    private static final int ADC_MAX_VALUE = 4095;
    private static final double ADC_REFERENCE_VOLTS = 3.3;

    // =========================================================================
    //                          CONSTRUCTORS
    // =========================================================================

    /**
     * Create a new PicoController.
     * You must call connect() before using other methods.
     */
    public PicoController() {
        // Empty constructor - connection happens in connect()
    }

    /**
     * Create a new PicoController with debug mode enabled.
     *
     * @param debug If true, print debug messages to console
     */
    public PicoController(boolean debug) {
        this.debugMode = debug;
    }

    // =========================================================================
    //                       CONNECTION METHODS
    // =========================================================================

    /**
     * Connect to the Pico automatically (finds the correct port).
     *
     * @return true if connection successful, false otherwise
     */
    public boolean connect() {
        // Get all available serial ports
        SerialPort[] ports = SerialPort.getCommPorts();

        if (ports.length == 0) {
            System.err.println("ERROR: No serial ports found!");
            System.err.println("Make sure your Pico is connected via USB.");
            return false;
        }

        // Try each port to find the Pico
        for (SerialPort port : ports) {
            debug("Trying port: " + port.getSystemPortName());

            if (tryConnect(port)) {
                return true;
            }
        }

        System.err.println("ERROR: Could not find Pico on any port.");
        System.err.println("Available ports:");
        for (SerialPort port : ports) {
            System.err.println("  - " + port.getSystemPortName() +
                             " (" + port.getDescriptivePortName() + ")");
        }
        return false;
    }

    /**
     * Connect to the Pico on a specific port.
     *
     * @param portName The port name (e.g., "COM3" on Windows, "/dev/ttyACM0" on Linux)
     * @return true if connection successful, false otherwise
     */
    public boolean connect(String portName) {
        SerialPort port = SerialPort.getCommPort(portName);
        return tryConnect(port);
    }

    /**
     * Attempt to connect to a specific serial port.
     */
    private boolean tryConnect(SerialPort port) {
        try {
            // Configure the port
            port.setBaudRate(BAUD_RATE);
            port.setNumDataBits(8);
            port.setNumStopBits(1);
            port.setParity(SerialPort.NO_PARITY);
            port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                                   TIMEOUT_MS, TIMEOUT_MS);

            // Try to open the port
            if (!port.openPort()) {
                debug("Could not open port: " + port.getSystemPortName());
                return false;
            }

            // Set up streams
            this.serialPort = port;
            this.writer = new PrintWriter(port.getOutputStream(), true);
            this.reader = new BufferedReader(
                new InputStreamReader(port.getInputStream()));

            // Wait for the Pico to be ready
            Thread.sleep(500);

            // Clear any startup messages
            while (reader.ready()) {
                reader.readLine();
            }

            // Temporarily set connected to true so sendCommand works for PING
            this.connected = true;

            // Test the connection with PING
            String response = sendCommand("PING");

            if (response != null && response.contains("PONG")) {
                System.out.println("Connected to Pico on " + port.getSystemPortName());
                return true;
            } else {
                this.connected = false;
                port.closePort();
                return false;
            }

        } catch (Exception e) {
            debug("Connection error: " + e.getMessage());
            this.connected = false;
            if (port.isOpen()) {
                port.closePort();
            }
            return false;
        }
    }

    /**
     * Disconnect from the Pico.
     */
    public void disconnect() {
        if (serialPort != null && serialPort.isOpen()) {
            try {
                writer.close();
                reader.close();
            } catch (IOException e) {
                // Ignore
            }
            serialPort.closePort();
            connected = false;
            System.out.println("Disconnected from Pico.");
        }
    }

    /**
     * Check if currently connected to the Pico.
     *
     * @return true if connected, false otherwise
     */
    public boolean isConnected() {
        return connected && serialPort != null && serialPort.isOpen();
    }

    // =========================================================================
    //                         LED CONTROL METHODS
    // =========================================================================

    /**
     * Turn the onboard LED ON.
     * Works on both Pico and Pico W boards!
     *
     * @return true if successful
     */
    public boolean ledOn() {
        return sendAndVerify("LED_ON");
    }

    /**
     * Turn the onboard LED OFF.
     * Works on both Pico and Pico W boards!
     *
     * @return true if successful
     */
    public boolean ledOff() {
        return sendAndVerify("LED_OFF");
    }

    /**
     * Toggle the LED (if on, turn off; if off, turn on).
     * Works on both Pico and Pico W boards!
     *
     * @return true if successful
     */
    public boolean ledToggle() {
        return sendAndVerify("LED_TOGGLE");
    }

    /**
     * Make the LED blink with the specified delay.
     * Works on both Pico and Pico W boards!
     *
     * @param delayMs Delay between blinks in milliseconds (10-10000)
     * @return true if successful
     */
    public boolean ledBlink(int delayMs) {
        return sendAndVerify("LED_BLINK," + delayMs);
    }

    /**
     * Get the current LED state.
     *
     * @return "ON", "OFF", "BLINKING", or null if error
     */
    public String getLedState() {
        String response = sendCommand("LED_STATE");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    // =========================================================================
    //                    HARDWARE TIMER METHODS (LAB 2)
    // =========================================================================

    /**
     * Start a hardware timer with specified interval and action.
     * 
     * This is a general-purpose timer - similar to Arduino's add_repeating_timer_ms().
     * The timer runs on the Pico's hardware, using interrupts for precise timing.
     * 
     * ACTIONS:
     * - "TOGGLE": LED toggles (ON→OFF or OFF→ON) each interval - creates blinking
     * - "ON": LED turns ON each interval - creates pulses with custom duty cycle
     * - "OFF": LED turns OFF each interval - can be used for timing without LED
     * - "NONE": No LED action - pure timing (for advanced use)
     * 
     * What happens:
     * - Timer starts and runs independently on the Pico
     * - Every 'intervalMs' milliseconds, the specified action executes
     * - Your Java program is FREE to do other work while this happens!
     * 
     * Example - Simple blink with TOGGLE:
     *     pico.timerStart(500, "TOGGLE");  // Toggle every 500ms = blinking
     * 
     * Example - Pulse effect with ON:
     *     pico.ledOff();                   // Start with LED off
     *     pico.timerStart(100, "ON");      // LED turns ON every 100ms
     *     pico.sleep(20);                  // Let it stay on briefly
     *     pico.timerStop();                // Creates a short pulse!
     * 
     * Example - Complex pattern:
     *     pico.timerStart(200, "TOGGLE");  // Fast blink
     *     pico.sleep(3000);
     *     pico.timerSetInterval(1000);     // Slow blink (keep TOGGLE action)
     *     pico.sleep(3000);
     *     pico.timerStop();
     *
     * @param intervalMs Interval in milliseconds (10-10000)
     * @param action Action to perform: "TOGGLE", "ON", "OFF", or "NONE"
     * @return true if successful
     */
    public boolean timerStart(int intervalMs, String action) {
        return sendAndVerify("TIMER_START," + intervalMs + "," + action);
    }

    /**
     * Start a hardware timer with TOGGLE action (default for blinking).
     * This is a convenience method - same as timerStart(intervalMs, "TOGGLE").
     * 
     * @param intervalMs Interval in milliseconds (10-10000)
     * @return true if successful
     */
    public boolean timerStart(int intervalMs) {
        return timerStart(intervalMs, "TOGGLE");
    }

    /**
     * Stop the hardware timer.
     * The onboard LED is turned OFF when the timer stops.
     *
     * @return true if successful (false if no timer was running)
     */
    public boolean timerStop() {
        return sendAndVerify("TIMER_STOP");
    }

    /**
     * Change the timer interval while it's running.
     * This lets you create dynamic patterns without stopping/restarting.
     * The action remains the same.
     * 
     * Example - Accelerating blink:
     *     pico.timerStart(1000, "TOGGLE");
     *     pico.sleep(2000);
     *     pico.timerSetInterval(500);   // Speed up!
     *     pico.sleep(2000);
     *     pico.timerSetInterval(200);   // Even faster!
     *
     * @param intervalMs New interval in milliseconds (10-10000)
     * @return true if successful
     */
    public boolean timerSetInterval(int intervalMs) {
        return sendAndVerify("TIMER_INTERVAL," + intervalMs);
    }

    /**
     * Change the timer action while it's running.
     * This lets you switch behaviors without stopping/restarting.
     * The interval remains the same.
     * 
     * Example - Switch from blinking to pulsing:
     *     pico.timerStart(200, "TOGGLE");    // Blinking
     *     pico.sleep(2000);
     *     pico.timerSetAction("ON");          // Now creates pulses
     *     pico.sleep(2000);
     *
     * @param action New action: "TOGGLE", "ON", "OFF", or "NONE"
     * @return true if successful
     */
    public boolean timerSetAction(String action) {
        return sendAndVerify("TIMER_ACTION," + action);
    }

    /**
     * Get the hardware timer status.
     *
     * @return Status string (e.g., "RUNNING,500,TOGGLE" or "STOPPED"), or null if error
     */
    public String timerStatus() {
        String response = sendCommand("TIMER_STATUS");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    /**
     * Check if hardware timer is currently running.
     *
     * @return true if timer is running, false otherwise
     */
    public boolean isTimerRunning() {
        String status = timerStatus();
        return status != null && status.startsWith("RUNNING");
    }
    
    /**
     * Get the current timer interval in milliseconds.
     * Returns 0 if timer is not running.
     *
     * @return Current interval in ms, or 0 if timer is stopped
     */
    public int getTimerInterval() {
        String status = timerStatus();
        if (status != null && status.startsWith("RUNNING,")) {
            try {
                String[] parts = status.split(",");
                return Integer.parseInt(parts[1]);
            } catch (Exception e) {
                return 0;
            }
        }
        return 0;
    }

    /**
     * Get the current timer action.
     * Returns null if timer is not running.
     *
     * @return Current action ("TOGGLE", "ON", "OFF", "NONE"), or null if stopped
     */
    public String getTimerAction() {
        String status = timerStatus();
        if (status != null && status.startsWith("RUNNING,")) {
            try {
                String[] parts = status.split(",");
                return parts[2];
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    // =========================================================================
    //                         GPIO CONTROL METHODS
    // =========================================================================

    /**
     * Set a GPIO pin to OUTPUT mode.
     *
     * @param pin The GPIO pin number (0-28)
     * @return true if successful
     */
    public boolean setPinOutput(int pin) {
        return sendAndVerify("GPIO_MODE," + pin + ",OUTPUT");
    }

    /**
     * Set a GPIO pin to INPUT mode.
     *
     * @param pin The GPIO pin number (0-28)
     * @return true if successful
     */
    public boolean setPinInput(int pin) {
        return sendAndVerify("GPIO_MODE," + pin + ",INPUT");
    }

    /**
     * Set a GPIO pin to INPUT_PULLUP mode.
     *
     * @param pin The GPIO pin number (0-28)
     * @return true if successful
     */
    public boolean setPinInputPullup(int pin) {
        return sendAndVerify("GPIO_MODE," + pin + ",INPUT_PULLUP");
    }

    /**
     * Set a GPIO pin HIGH (3.3V) or LOW (0V).
     *
     * @param pin The GPIO pin number (0-28)
     * @param high true for HIGH (3.3V), false for LOW (0V)
     * @return true if successful
     */
    public boolean digitalWrite(int pin, boolean high) {
        if (high) {
            return sendAndVerify("GPIO_HIGH," + pin);
        } else {
            return sendAndVerify("GPIO_LOW," + pin);
        }
    }

    /**
     * Read the value of a GPIO pin.
     *
     * @param pin The GPIO pin number (0-28)
     * @return true if HIGH, false if LOW or error
     */
    public boolean digitalRead(int pin) {
        String response = sendCommand("GPIO_READ," + pin);
        return response != null && response.contains("HIGH");
    }

    // =========================================================================
    //                    ANALOG INPUT & PWM OUTPUT METHODS
    // =========================================================================

    /**
     * Read the analog voltage on an ADC pin as a raw number.
     *
     * Only GP26, GP27 and GP28 can read analog values.
     * 0 means 0V and 4095 means 3.3V.
     *
     * Example - Read a potentiometer:
     *     int value = pico.analogRead(26);
     *     System.out.println("Knob position: " + value);
     *
     * @param pin The ADC pin (26, 27 or 28)
     * @return Value 0-4095, or -1 if error
     */
    public int analogRead(int pin) {
        String data = sendForData("ANALOG_READ," + pin);
        if (data != null) {
            try {
                return Integer.parseInt(data);
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Read the analog voltage on an ADC pin in volts.
     *
     * Example:
     *     double volts = pico.analogReadVoltage(26);
     *     System.out.printf("Voltage: %.2f V%n", volts);
     *
     * @param pin The ADC pin (26, 27 or 28)
     * @return Voltage 0.0-3.3, or Double.NaN if error
     */
    public double analogReadVoltage(int pin) {
        int raw = analogRead(pin);
        if (raw < 0) {
            return Double.NaN;
        }
        return raw * ADC_REFERENCE_VOLTS / ADC_MAX_VALUE;
    }

    /**
     * Output a PWM (pulse-width modulation) signal on a GPIO pin.
     *
     * PWM switches the pin on and off very quickly. The duty cycle is the
     * fraction of time the pin is ON:
     * - 0 = always OFF (0%)
     * - 128 = half the time (50%)
     * - 255 = always ON (100%)
     *
     * Example - Fade an external LED on GP15:
     *     for (int duty = 0; duty <= 255; duty += 5) {
     *         pico.pwmWrite(15, duty);
     *         pico.sleep(20);
     *     }
     *
     * @param pin The GPIO pin number (0-28)
     * @param duty Duty cycle (0-255)
     * @return true if successful
     */
    public boolean pwmWrite(int pin, int duty) {
        if (duty < 0 || duty > 255) {
            System.err.println("ERROR: Duty cycle must be 0-255");
            return false;
        }
        return sendAndVerify("PWM_WRITE," + pin + "," + duty);
    }

    /**
     * Set the PWM frequency (how many on/off cycles per second).
     *
     * The default is 1000 Hz. The new frequency applies to the next pwmWrite() call.
     * Low frequencies (e.g., 440 Hz) can play tones on a passive buzzer.
     *
     * @param hz Frequency in Hz (100-100000)
     * @return true if successful
     */
    public boolean pwmSetFrequency(int hz) {
        return sendAndVerify("PWM_FREQ," + hz);
    }

    /**
     * Stop the PWM signal on a pin and set it LOW.
     *
     * @param pin The GPIO pin number (0-28)
     * @return true if successful
     */
    public boolean pwmStop(int pin) {
        return sendAndVerify("PWM_STOP," + pin);
    }

    // =========================================================================
    //                              I2C METHODS
    // =========================================================================

    /**
     * Start the I2C bus on the default pins (SDA = GP4, SCL = GP5) at 100 kHz.
     *
     * I2C lets the Pico talk to many devices (displays, sensors) using just two
     * wires. Each device has its own address (e.g., 0x3C for most OLED displays).
     *
     * Example - Find connected devices:
     *     pico.i2cBegin();
     *     int[] devices = pico.i2cScan();
     *     for (int address : devices) {
     *         System.out.printf("Found device at 0x%02X%n", address);
     *     }
     *
     * @return true if successful
     */
    public boolean i2cBegin() {
        return sendAndVerify("I2C_BEGIN");
    }

    /**
     * Start the I2C bus on specific pins at 100 kHz.
     *
     * Valid pin pairs (SDA, SCL), e.g.: (4, 5), (0, 1), (16, 17), (2, 3), (26, 27).
     *
     * @param sda The SDA (data) pin
     * @param scl The SCL (clock) pin
     * @return true if successful
     */
    public boolean i2cBegin(int sda, int scl) {
        return sendAndVerify("I2C_BEGIN," + sda + "," + scl);
    }

    /**
     * Start the I2C bus on specific pins and speed.
     *
     * @param sda The SDA (data) pin
     * @param scl The SCL (clock) pin
     * @param hz Bus speed in Hz (10000-1000000, typically 100000 or 400000)
     * @return true if successful
     */
    public boolean i2cBegin(int sda, int scl, int hz) {
        return sendAndVerify("I2C_BEGIN," + sda + "," + scl + "," + hz);
    }

    /**
     * Stop the I2C bus and release its pins.
     *
     * @return true if successful
     */
    public boolean i2cEnd() {
        return sendAndVerify("I2C_END");
    }

    /**
     * Find the addresses of all devices connected to the I2C bus.
     *
     * @return Array of addresses (empty if no devices found), or null if error
     */
    public int[] i2cScan() {
        String data = sendForData("I2C_SCAN");
        if (data == null) {
            return null;
        }
        if (data.equals("NONE")) {
            return new int[0];
        }
        return parseByteList(data);
    }

    /**
     * Write bytes to an I2C device.
     *
     * Example - Send two bytes to the device at address 0x3C:
     *     pico.i2cWrite(0x3C, 0x00, 0xAF);
     *
     * @param address The device address (0x08-0x77)
     * @param data 1-32 bytes to send (each 0-255)
     * @return true if the device acknowledged the data
     */
    public boolean i2cWrite(int address, int... data) {
        if (data.length < 1 || data.length > 32) {
            System.err.println("ERROR: I2C write must contain 1-32 bytes");
            return false;
        }
        StringBuilder command = new StringBuilder("I2C_WRITE,").append(toHex(address));
        for (int b : data) {
            if (b < 0 || b > 255) {
                System.err.println("ERROR: I2C bytes must be 0-255");
                return false;
            }
            command.append(',').append(toHex(b));
        }
        return sendAndVerify(command.toString());
    }

    /**
     * Write one value to a device register (a common I2C pattern).
     * Same as i2cWrite(address, register, value).
     *
     * @param address The device address (0x08-0x77)
     * @param register The register number (0-255)
     * @param value The value to write (0-255)
     * @return true if the device acknowledged the data
     */
    public boolean i2cWriteRegister(int address, int register, int value) {
        return i2cWrite(address, register, value);
    }

    /**
     * Read bytes from an I2C device.
     *
     * @param address The device address (0x08-0x77)
     * @param count Number of bytes to read (1-32)
     * @return Array of bytes (each 0-255), or null if error
     */
    public int[] i2cRead(int address, int count) {
        String data = sendForData("I2C_READ," + toHex(address) + "," + count);
        return data != null ? parseByteList(data) : null;
    }

    /**
     * Read bytes from a device, starting at a register (a common I2C pattern).
     *
     * Example - Read the chip ID of a BME280 sensor (register 0xD0, should be 0x60):
     *     int[] id = pico.i2cReadRegister(0x76, 0xD0, 1);
     *
     * @param address The device address (0x08-0x77)
     * @param register The first register to read (0-255)
     * @param count Number of bytes to read (1-32)
     * @return Array of bytes (each 0-255), or null if error
     */
    public int[] i2cReadRegister(int address, int register, int count) {
        String data = sendForData("I2C_READ_REG," + toHex(address) + "," + toHex(register) + "," + count);
        return data != null ? parseByteList(data) : null;
    }

    // =========================================================================
    //                         SERVO CONTROL METHODS (LAB 3)
    // =========================================================================

    /**
     * Attach a servo motor to a GPIO pin.
     * 
     * This initializes the servo and sets it to 90 degrees (center position).
     * Only one servo can be attached at a time.
     * 
     * Example:
     *     pico.servoAttach(9);  // Attach servo to GPIO 9
     *
     * @param pin The GPIO pin number (0-28, recommend GP9)
     * @return true if successful
     */
    public boolean servoAttach(int pin) {
        return sendAndVerify("SERVO_ATTACH," + pin);
    }

    /**
     * Set the servo to a specific angle.
     * 
     * The servo will move to the specified angle:
     * - 0° = fully counter-clockwise
     * - 90° = center position
     * - 180° = fully clockwise
     * 
     * The servo moves at its own speed (usually ~60°/0.1s for SG90).
     * If you need smooth animation, use small angle steps with delays.
     * 
     * Example - Simple movement:
     *     pico.servoWrite(0);     // Move to 0 degrees
     *     pico.sleep(1000);       // Wait for servo to reach position
     *     pico.servoWrite(180);   // Move to 180 degrees
     * 
     * Example - Smooth sweep:
     *     for (int angle = 0; angle <= 180; angle++) {
     *         pico.servoWrite(angle);
     *         pico.sleep(15);  // Small delay for smooth motion
     *     }
     *
     * @param angle The angle in degrees (0-180)
     * @return true if successful
     */
    public boolean servoWrite(int angle) {
        if (angle < 0 || angle > 180) {
            System.err.println("ERROR: Angle must be 0-180 degrees");
            return false;
        }
        return sendAndVerify("SERVO_WRITE," + angle);
    }

    /**
     * Get the current servo position.
     * 
     * Returns the last angle that was written to the servo.
     * Note: This returns the commanded position, not the actual position
     * (the servo might still be moving to this position).
     *
     * @return Current servo angle (0-180), or -1 if error
     */
    public int servoRead() {
        String response = sendCommand("SERVO_READ");
        if (response != null && response.startsWith("OK:")) {
            try {
                return Integer.parseInt(response.substring(3));
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Detach the servo and release the pin.
     * 
     * This stops sending control pulses to the servo, allowing it to move freely.
     * The servo will no longer hold its position.
     * 
     * Always detach when done to save power and prevent servo jitter.
     *
     * @return true if successful
     */
    public boolean servoDetach() {
        return sendAndVerify("SERVO_DETACH");
    }

    /**
     * Smoothly move servo from current position to target angle.
     * 
     * This is a helper method that creates smooth servo animation by moving
     * in small steps. The servo will take approximately:
     *   - stepDelay * |currentAngle - targetAngle| milliseconds
     * 
     * Example:
     *     pico.servoSmoothMove(180, 15);  // Smooth move to 180° with 15ms steps
     *
     * @param targetAngle The target angle (0-180)
     * @param stepDelay Delay between each degree step in ms (recommend 10-20)
     * @return true if successful
     */
    public boolean servoSmoothMove(int targetAngle, int stepDelay) {
        int currentAngle = servoRead();
        if (currentAngle < 0) {
            System.err.println("ERROR: Cannot read current servo position");
            return false;
        }
        
        if (targetAngle < 0 || targetAngle > 180) {
            System.err.println("ERROR: Target angle must be 0-180 degrees");
            return false;
        }
        
        // Determine direction
        int step = (currentAngle < targetAngle) ? 1 : -1;
        
        // Move smoothly
        for (int angle = currentAngle; 
             (step > 0 && angle <= targetAngle) || (step < 0 && angle >= targetAngle); 
             angle += step) {
            if (!servoWrite(angle)) {
                return false;
            }
            sleep(stepDelay);
        }
        
        return true;
    }

    /**
     * Perform a servo sweep from start angle to end angle.
     * 
     * This is a helper method for creating sweep animations.
     * 
     * Example - Full sweep:
     *     pico.servoSweep(0, 180, 10);  // Sweep from 0° to 180° with 10ms steps
     *
     * @param startAngle Starting angle (0-180)
     * @param endAngle Ending angle (0-180)
     * @param stepDelay Delay between each degree step in ms
     * @return true if successful
     */
    public boolean servoSweep(int startAngle, int endAngle, int stepDelay) {
        if (!servoWrite(startAngle)) {
            return false;
        }
        sleep(500);  // Let servo reach start position
        
        return servoSmoothMove(endAngle, stepDelay);
    }

    // =========================================================================
    //                    DHT SENSOR METHODS (LAB 5)
    // =========================================================================

    /**
     * Attach a DHT11 temperature/humidity sensor to a GPIO pin.
     * 
     * DHT11 is a common low-cost sensor that measures:
     * - Temperature: 0-50°C (±2°C accuracy)
     * - Humidity: 20-90% RH (±5% accuracy)
     * 
     * The sensor needs 1 second to initialize after attachment.
     * 
     * WIRING (DHT11):
     * - Pin 1 (leftmost) → 3.3V or 5V
     * - Pin 2 → GPIO data pin (e.g., GP16)
     * - Pin 3 → Not connected
     * - Pin 4 (rightmost) → GND
     * 
     * Note: A 10kΩ pull-up resistor between data pin and VCC is recommended
     * (some DHT11 modules have this built-in).
     * 
     * Example:
     *     pico.dhtAttach(16);  // Attach DHT11 to GPIO 16
     *
     * @param pin The GPIO pin number (0-28, recommend GP16)
     * @return true if successful
     */
    public boolean dhtAttach(int pin) {
        return sendAndVerify("DHT_ATTACH," + pin, LONG_TIMEOUT_MS);
    }

    /**
     * Read both temperature and humidity from the DHT sensor.
     * 
     * Returns an array with two values:
     * - [0] = temperature in Celsius
     * - [1] = humidity in percentage (0-100)
     * 
     * Reading takes about 250ms, so don't call this too frequently!
     * Recommended: Wait at least 2 seconds between readings.
     * 
     * Example:
     *     float[] data = pico.dhtRead();
     *     if (data != null) {
     *         System.out.println("Temperature: " + data[0] + "°C");
     *         System.out.println("Humidity: " + data[1] + "%");
     *     }
     *
     * @return Array [temperature, humidity], or null if error
     */
    public float[] dhtRead() {
        String response = sendCommand("DHT_READ");
        if (response != null && response.startsWith("OK:")) {
            try {
                String data = response.substring(3);
                String[] parts = data.split(",");
                if (parts.length == 2) {
                    float temp = Float.parseFloat(parts[0]);
                    float humidity = Float.parseFloat(parts[1]);
                    return new float[]{temp, humidity};
                }
            } catch (Exception e) {
                System.err.println("ERROR: Failed to parse DHT data");
            }
        }
        return null;
    }

    /**
     * Read only the temperature from the DHT sensor.
     * 
     * Returns temperature in Celsius.
     * Reading takes about 250ms.
     * 
     * Example:
     *     float temp = pico.dhtGetTemperature();
     *     System.out.println("Temperature: " + temp + "°C");
     *
     * @return Temperature in Celsius, or Float.NaN if error
     */
    public float dhtGetTemperature() {
        String response = sendCommand("DHT_TEMP");
        if (response != null && response.startsWith("OK:")) {
            try {
                return Float.parseFloat(response.substring(3));
            } catch (NumberFormatException e) {
                return Float.NaN;
            }
        }
        return Float.NaN;
    }

    /**
     * Read only the humidity from the DHT sensor.
     * 
     * Returns humidity as a percentage (0-100).
     * Reading takes about 250ms.
     * 
     * Example:
     *     float humidity = pico.dhtGetHumidity();
     *     System.out.println("Humidity: " + humidity + "%");
     *
     * @return Humidity percentage (0-100), or Float.NaN if error
     */
    public float dhtGetHumidity() {
        String response = sendCommand("DHT_HUMIDITY");
        if (response != null && response.startsWith("OK:")) {
            try {
                return Float.parseFloat(response.substring(3));
            } catch (NumberFormatException e) {
                return Float.NaN;
            }
        }
        return Float.NaN;
    }

    /**
     * Detach the DHT sensor and release resources.
     * 
     * Always detach when done to free up the GPIO pin and memory.
     *
     * @return true if successful
     */
    public boolean dhtDetach() {
        return sendAndVerify("DHT_DETACH");
    }

    // =========================================================================
    //                    WIFI ACCESS POINT METHODS (LAB 6)
    // =========================================================================

    /**
     * Start the Pico as a WiFi Access Point.
     * The Pico creates its own WiFi network that phones/laptops can join.
     * No external router needed!
     * 
     * The AP IP is always 192.168.4.1.
     * 
     * Example:
     *     pico.wifiAPStart("EECS1021_IoT", "eecs1021");
     *     String ip = pico.wifiAPGetIP();  // "192.168.4.1"
     *
     * @param ssid Network name to broadcast (case-sensitive, max 32 chars, no commas)
     * @param password Network password (min 8 chars, or empty for open network)
     * @return true if AP started successfully
     */
    public boolean wifiAPStart(String ssid, String password) {
        if (ssid == null || ssid.isEmpty() || ssid.length() > 32 || ssid.contains(",")) {
            System.err.println("ERROR: SSID must be 1-32 characters and cannot contain commas");
            return false;
        }
        if (password == null) {
            password = "";
        }
        return sendAndVerify("WIFI_AP_START," + ssid + "," + password, LONG_TIMEOUT_MS);
    }

    /**
     * Stop the WiFi Access Point.
     * Also stops the web server and MQTT broker if running.
     *
     * @return true if stopped successfully
     */
    public boolean wifiAPStop() {
        return sendAndVerify("WIFI_AP_STOP");
    }

    /**
     * Get the Access Point status.
     * 
     * Returns a status string:
     * - "ACTIVE,ssid,ip,num_clients" when AP is running
     * - "INACTIVE" when AP is not running
     *
     * @return Status string, or null if error
     */
    public String wifiAPStatus() {
        String response = sendCommand("WIFI_AP_STATUS");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    /**
     * Get the Pico's Access Point IP address (usually 192.168.4.1).
     *
     * @return IP address string, or null if AP not active
     */
    public String wifiAPGetIP() {
        String response = sendCommand("WIFI_AP_IP");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    // =========================================================================
    //                    MQTT BROKER METHODS (LAB 6)
    // =========================================================================

    /**
     * Start the MQTT broker on the Pico (port 1883).
     * The Pico becomes an MQTT broker that clients can connect to.
     * Must start the WiFi AP first.
     * 
     * MQTT clients (phone apps, etc.) connect to 192.168.4.1:1883
     * 
     * Example:
     *     pico.mqttStart();
     *
     * @return true if MQTT broker started
     */
    public boolean mqttStart() {
        return sendAndVerify("MQTT_START");
    }

    /**
     * Stop the MQTT broker.
     *
     * @return true if stopped
     */
    public boolean mqttStop() {
        return sendAndVerify("MQTT_STOP");
    }

    /**
     * Publish a message to an MQTT topic.
     * All subscribers to that topic will receive the message.
     * 
     * Example:
     *     pico.mqttPublish("eecs1021/temperature", "23.5");
     *     pico.mqttPublish("eecs1021/humidity", "61.0");
     *
     * @param topic The MQTT topic (e.g., "eecs1021/temperature", no commas)
     * @param message The message payload
     * @return true if published
     */
    public boolean mqttPublish(String topic, String message) {
        if (topic == null || topic.isEmpty() || topic.contains(",")) {
            System.err.println("ERROR: MQTT topic cannot be empty or contain commas");
            return false;
        }
        return sendAndVerify("MQTT_PUBLISH," + topic + "," + message);
    }

    /**
     * Start automatic MQTT publishing of sensor data.
     * The Pico reads the DHT11 and publishes to:
     * - "eecs1021/temperature" (value in Celsius)
     * - "eecs1021/humidity" (value in %)
     * 
     * Must have DHT11 attached and MQTT broker running.
     * 
     * Example:
     *     pico.mqttAutoStart(5000);  // Publish every 5 seconds
     *
     * @param intervalMs Publishing interval in milliseconds (min 2000)
     * @return true if auto-publish started
     */
    public boolean mqttAutoStart(int intervalMs) {
        return sendAndVerify("MQTT_AUTO_START," + intervalMs);
    }

    /**
     * Stop automatic MQTT publishing.
     *
     * @return true if stopped
     */
    public boolean mqttAutoStop() {
        return sendAndVerify("MQTT_AUTO_STOP");
    }

    /**
     * Get MQTT broker status.
     * 
     * Returns:
     * - "RUNNING,clients,subscriptions,AUTO_ON/OFF"
     * - "STOPPED"
     *
     * @return Status string, or null if error
     */
    public String mqttStatus() {
        String response = sendCommand("MQTT_STATUS");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    // =========================================================================
    //                    WEB SERVER METHODS (LAB 6)
    // =========================================================================

    /**
     * Start the web server on the Pico (port 80).
     * Serves a live IoT Weather Station dashboard, or your own plain page
     * once you use webSetTitle() / webSet().
     * Must start the WiFi AP first.
     * 
     * Access at http://192.168.4.1 from any device on the Pico's WiFi.
     *
     * @return true if web server started
     */
    public boolean webServerStart() {
        return sendAndVerify("WEB_START");
    }

    /**
     * Stop the web server.
     *
     * @return true if stopped
     */
    public boolean webServerStop() {
        return sendAndVerify("WEB_STOP");
    }

    /**
     * Set the heading of your own web page.
     *
     * Calling this (or webSet) replaces the weather dashboard with a plain
     * page that shows only the title and the rows you send with webSet().
     *
     * @param title Page heading (e.g., "Ultrasonic Sensor")
     * @return true if set
     */
    public boolean webSetTitle(String title) {
        if (title == null || title.isEmpty()) {
            System.err.println("ERROR: Title must not be empty");
            return false;
        }
        return sendAndVerify("WEB_TITLE," + title);
    }

    /**
     * Show a value on your own web page, as one "label | value" table row.
     *
     * Calling it again with the same label updates that row instead of
     * adding a new one, so you can call it in a loop with fresh readings.
     * Up to 16 rows.
     *
     * Example: pico.webSet("Distance (cm)", 42.5);
     *
     * @param label Row name (must not contain commas)
     * @param value Anything: a number, text, boolean... (shown with toString())
     * @return true if set
     */
    public boolean webSet(String label, Object value) {
        if (label == null || label.isEmpty() || label.contains(",")) {
            System.err.println("ERROR: Label must be non-empty and must not contain commas");
            return false;
        }
        return sendAndVerify("WEB_SET," + label + "," + value);
    }

    /**
     * Remove all rows from your web page and go back to the weather dashboard.
     *
     * @return true if cleared
     */
    public boolean webClear() {
        return sendAndVerify("WEB_CLEAR");
    }

    /**
     * Set how often the phone reloads the page (default 5 seconds).
     *
     * @param seconds 1 to 60
     * @return true if set
     */
    public boolean webSetRefresh(int seconds) {
        return sendAndVerify("WEB_REFRESH," + seconds);
    }

    // =========================================================================
    //                         UTILITY METHODS
    // =========================================================================

    /**
     * Test the connection to the Pico.
     *
     * @return true if Pico responds correctly
     */
    public boolean ping() {
        String response = sendCommand("PING");
        return response != null && response.contains("PONG");
    }

    /**
     * Get information about the connected Pico.
     *
     * @return Information string, or null if error
     */
    public String getInfo() {
        String response = sendCommand("INFO");
        if (response != null && response.startsWith("OK:")) {
            return response.substring(3);
        }
        return null;
    }

    /**
     * Get the list of commands supported by the firmware.
     *
     * Example:
     *     System.out.println(pico.getHelp());
     *
     * @return Multi-line help text, or null if error
     */
    public String getHelp() {
        String response = sendCommand("HELP");
        if (response == null || response.startsWith("ERROR:")) {
            return null;
        }
        StringBuilder help = new StringBuilder(response);
        try {
            String line;
            while ((line = reader.readLine()) != null && !line.startsWith("OK")) {
                help.append(System.lineSeparator()).append(line);
            }
        } catch (IOException e) {
            debug("HELP read ended: " + e.getMessage());
        }
        return help.toString();
    }

    /**
     * Wait for a specified time (convenience method).
     *
     * @param milliseconds Time to wait in milliseconds
     */
    public void sleep(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // =========================================================================
    //                    INTERNAL COMMUNICATION METHODS
    // =========================================================================

    /**
     * Send a command with a custom timeout (for long-running operations like
     * starting the WiFi AP or attaching the DHT sensor).
     */
    private String sendCommand(String command, int timeoutMs) {
        if (!isConnected()) {
            System.err.println("ERROR: Not connected to Pico!");
            return null;
        }

        try {
            serialPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                                         timeoutMs, timeoutMs);
            String result = sendCommand(command);
            serialPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                                         TIMEOUT_MS, TIMEOUT_MS);
            return result;
        } catch (Exception e) {
            serialPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING,
                                         TIMEOUT_MS, TIMEOUT_MS);
            return null;
        }
    }

    /**
     * Send a command and return the response.
     */
    private String sendCommand(String command) {
        if (!isConnected()) {
            System.err.println("ERROR: Not connected to Pico!");
            return null;
        }

        if (command.length() > MAX_COMMAND_LENGTH) {
            System.err.println("ERROR: Command too long (max " + MAX_COMMAND_LENGTH +
                               " characters): " + command);
            return null;
        }
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            System.err.println("ERROR: Command must not contain line breaks: " + command);
            return null;
        }

        try {
            debug("Sending: " + command);

            // Clear any pending input
            while (reader.ready()) {
                reader.readLine();
            }

            // Send the command
            writer.println(command);
            writer.flush();

            // Read the response
            // NOTE: When the port opens, the Pico may reboot and print a READY line.
            // If that READY line arrives right after we send a command, it can be read
            // here instead of the actual response. We'll skip READY/blank lines.
            String response = reader.readLine();
            int skips = 0;
            while (response != null &&
                   (response.isBlank() || response.startsWith("READY:")) &&
                   skips < 5) {
                debug("Skipping non-response line: " + response);
                response = reader.readLine();
                skips++;
            }
            debug("Received: " + response);

            return response;

        } catch (IOException e) {
            System.err.println("Communication error: " + e.getMessage());
            return null;
        }
    }

    /**
     * Send a command and verify it succeeded.
     */
    private boolean sendAndVerify(String command) {
        return checkResponse(sendCommand(command));
    }

    /**
     * Send a command with a custom timeout and verify it succeeded.
     */
    private boolean sendAndVerify(String command, int timeoutMs) {
        return checkResponse(sendCommand(command, timeoutMs));
    }

    /**
     * Send a command and return the data after "OK:", printing any Pico error.
     */
    private String sendForData(String command) {
        String response = sendCommand(command);
        if (response == null) {
            return null;
        }
        if (response.startsWith("OK:")) {
            return response.substring(3);
        }
        if (response.startsWith("ERROR:")) {
            System.err.println("Pico error: " + response);
        }
        return null;
    }

    /**
     * Parse a comma-separated list of numbers such as "0x3C,0x76".
     */
    private int[] parseByteList(String data) {
        try {
            String[] parts = data.split(",");
            int[] values = new int[parts.length];
            for (int i = 0; i < parts.length; i++) {
                values[i] = Integer.decode(parts[i].trim());
            }
            return values;
        } catch (NumberFormatException e) {
            System.err.println("ERROR: Failed to parse I2C data: " + data);
            return null;
        }
    }

    private static String toHex(int value) {
        return String.format("0x%02X", value);
    }

    /**
     * Return true if the response is OK, printing any Pico error.
     */
    private boolean checkResponse(String response) {
        if (response == null) {
            return false;
        }
        if (response.startsWith("ERROR:")) {
            System.err.println("Pico error: " + response);
            return false;
        }
        return response.startsWith("OK");
    }

    /**
     * Print a debug message if debug mode is enabled.
     */
    private void debug(String message) {
        if (debugMode) {
            System.out.println("[DEBUG] " + message);
        }
    }

    // =========================================================================
    //                         STATIC UTILITY METHODS
    // =========================================================================

    /**
     * List all available serial ports.
     * Useful for troubleshooting connection issues.
     */
    public static void listPorts() {
        SerialPort[] ports = SerialPort.getCommPorts();
        System.out.println("Available serial ports:");
        if (ports.length == 0) {
            System.out.println("  (none found)");
        } else {
            for (SerialPort port : ports) {
                System.out.println("  " + port.getSystemPortName() +
                                 " - " + port.getDescriptivePortName());
            }
        }
    }
}
