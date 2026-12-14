/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 09: I2C - 12-Key Capacitive Touch Sensor (MPR121)
 * ==========================================================================
 *
 * I2C lets the Pico talk to many devices over just two wires:
 *   SDA (data) and SCL (clock). Every device has its own 7-bit ADDRESS,
 *   and most devices store their settings and data in numbered REGISTERS.
 *
 * This example uses the Grove 12-Key Capacitive I2C Touch Sensor V3, which is
 * built around the MPR121 chip. It has 12 touch pads (keys 0-11) and tells
 * you which ones are being touched.
 *
 * WHAT YOU WILL LEARN:
 *   - Starting the I2C bus and scanning for connected devices
 *   - Writing to registers to configure a device
 *   - Reading a register and checking it against the datasheet
 *   - Reading two bytes and using each BIT as an on/off value
 *
 * WIRING (Grove cable or jumper wires):
 *   VCC -> 3V3 (pin 36)
 *   GND -> GND
 *   SDA -> GP4
 *   SCL -> GP5
 *
 * I2C ADDRESS: the Grove V3 board uses 0x5B by default (most other MPR121
 *   boards use 0x5A). The program searches 0x5A-0x5D, so any of them works.
 *
 * HOW TO TEST:
 *   Run the program, then touch the pads. The touched keys are printed
 *   for 30 seconds.
 *
 * @author Amin Mohammadi
 */
public class Example09_I2C {

    static final int RUN_SECONDS = 30;

    // MPR121 registers (from the MPR121 datasheet)
    static final int REG_TOUCH_STATUS = 0x00;  // 2 bytes: one bit per key
    static final int REG_TOUCH_THRESHOLD = 0x41;  // key 0 touch threshold; key n is at 0x41 + 2n
    static final int REG_FILTER_FIRST = 0x2B;  // baseline filter settings, 0x2B-0x35
    static final int REG_DEBOUNCE = 0x5B;
    static final int REG_CONFIG1 = 0x5C;
    static final int REG_CONFIG2 = 0x5D;
    static final int REG_ELECTRODE_CONFIG = 0x5E;  // 0 = stop mode, 0x8C = run with 12 keys
    static final int REG_SOFT_RESET = 0x80;

    static final int TOUCH_THRESHOLD = 12;  // smaller = more sensitive
    static final int RELEASE_THRESHOLD = 6;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        boolean started = false;
        int address = -1;
        try {
            System.out.println("=== EECS 1021 - Example 09: I2C Touch Sensor (MPR121) ===\n");

            // STEP 1: Start the bus on the default pins (SDA = GP4, SCL = GP5)
            //         Other pins: pico.i2cBegin(16, 17) or pico.i2cBegin(4, 5, 400000) for 400 kHz
            System.out.println("[1] Starting I2C on SDA = GP4, SCL = GP5...");
            started = pico.i2cBegin();
            if (!started) {
                return;
            }

            // STEP 2: Scan every address and look for the MPR121 (0x5A-0x5D)
            System.out.println("[2] Scanning for devices...");
            int[] devices = pico.i2cScan();
            if (devices == null || devices.length == 0) {
                System.out.println("    No devices found. Check wiring and power.");
                return;
            }
            for (int found : devices) {
                System.out.printf("    Found 0x%02X%n", found);
                if (found >= 0x5A && found <= 0x5D && address < 0) {
                    address = found;
                }
            }
            if (address < 0) {
                System.out.println("    No MPR121 found (expected an address from 0x5A to 0x5D).");
                return;
            }

            // STEP 3: Reset and configure the sensor
            System.out.printf("[3] Setting up MPR121 at 0x%02X...%n", address);
            if (!setupMpr121(pico, address)) {
                return;
            }

            // STEP 4: Read which keys are touched, and print whenever it changes
            System.out.println("[4] Touch the pads (" + RUN_SECONDS + " seconds)...\n");
            int lastTouched = -1;
            long end = System.currentTimeMillis() + RUN_SECONDS * 1000L;
            while (System.currentTimeMillis() < end) {
                int touched = readTouched(pico, address);
                if (touched >= 0 && touched != lastTouched) {
                    System.out.println("    Touched: " + describeKeys(touched));
                    lastTouched = touched;
                }
                pico.sleep(50);
            }

            System.out.println("\nDone!");
        } finally {
            if (started) {
                if (address >= 0) {
                    pico.i2cWriteRegister(address, REG_ELECTRODE_CONFIG, 0x00);  // stop sensing
                }
                pico.i2cEnd();
            }
            pico.disconnect();
        }
    }

    /**
     * Reset the MPR121 and turn on all 12 keys.
     * The chip must be in stop mode (register 0x5E = 0) while it is configured.
     */
    static boolean setupMpr121(PicoController pico, int address) {
        // Soft reset: writing 0x63 to register 0x80 restores all default settings
        pico.i2cWriteRegister(address, REG_SOFT_RESET, 0x63);
        pico.sleep(10);
        pico.i2cWriteRegister(address, REG_ELECTRODE_CONFIG, 0x00);

        // After a reset, CONFIG2 always reads 0x24. This checks it really is an MPR121.
        int[] config2 = pico.i2cReadRegister(address, REG_CONFIG2, 1);
        if (config2 == null || config2[0] != 0x24) {
            System.out.println("    This device did not respond like an MPR121.");
            return false;
        }

        // Touch and release thresholds for each key (touch at 0x41 + 2n, release right after it)
        for (int key = 0; key < 12; key++) {
            pico.i2cWriteRegister(address, REG_TOUCH_THRESHOLD + 2 * key, TOUCH_THRESHOLD);
            pico.i2cWriteRegister(address, REG_TOUCH_THRESHOLD + 2 * key + 1, RELEASE_THRESHOLD);
        }

        // Baseline filter: how the chip slowly adapts to its surroundings (datasheet defaults)
        int[] filter = {0x01, 0x01, 0x0E, 0x00, 0x01, 0x05, 0x01, 0x00, 0x00, 0x00, 0x00};
        for (int i = 0; i < filter.length; i++) {
            pico.i2cWriteRegister(address, REG_FILTER_FIRST + i, filter[i]);
        }

        pico.i2cWriteRegister(address, REG_DEBOUNCE, 0x00);  // no debounce
        pico.i2cWriteRegister(address, REG_CONFIG1, 0x10);   // 16 uA charge current
        pico.i2cWriteRegister(address, REG_CONFIG2, 0x20);   // 0.5 us charge time, 1 ms sample period

        // Run mode with keys 0-11 enabled: high bits 10 = load baseline, low bits 12 = 12 keys
        boolean ok = pico.i2cWriteRegister(address, REG_ELECTRODE_CONFIG, 0x8C);
        System.out.println(ok ? "    MPR121 ready" : "    Could not start the MPR121");
        return ok;
    }

    /**
     * Read the 12 touch bits: bit 0 = key 0 ... bit 11 = key 11 (1 = touched).
     * Byte 0 holds keys 0-7 and byte 1 holds keys 8-11.
     *
     * @return the 12 bits as a number, or -1 if the read failed
     */
    static int readTouched(PicoController pico, int address) {
        int[] raw = pico.i2cReadRegister(address, REG_TOUCH_STATUS, 2);
        if (raw == null) {
            return -1;
        }
        return ((raw[1] << 8) | raw[0]) & 0x0FFF;
    }

    /**
     * Turn the touch bits into text, e.g. "3 7" or "(none)".
     */
    static String describeKeys(int touched) {
        StringBuilder keys = new StringBuilder();
        for (int key = 0; key < 12; key++) {
            if ((touched & (1 << key)) != 0) {
                keys.append(key).append(' ');
            }
        }
        return keys.length() == 0 ? "(none)" : keys.toString().trim();
    }
}
