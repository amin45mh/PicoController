/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 12: Your Own Web Page (any sensor, any data)
 * ==========================================================================
 *
 * Example 10 shows the built-in weather page. Here YOU decide what the phone
 * shows: any label and any value, as a plain table with no design.
 *
 *     pico.webSetTitle("My Sensor");          // page heading
 *     pico.webSet("Distance (cm)", 42.5);     // one row: label | value
 *     pico.webSet("Distance (cm)", 40.1);     // same label = row is updated
 *
 * The value can be anything (int, double, boolean, String...). Read your
 * sensor in Java, then call webSet() with the result. The phone reloads the
 * page every few seconds, so it always shows the latest values.
 *
 * WHAT YOU WILL LEARN:
 *   - Putting your own data on a web page served by the Pico
 *   - Updating values in a loop
 *   - Choosing how often the page refreshes
 *
 * REQUIRES: Pico 2 W (the "W" has the WiFi chip).
 *
 * WIRING (optional - any sensor works the same way):
 *   Potentiometer: one side -> 3V3, other side -> GND, middle -> GP26
 *   Without it the reading just floats (random-looking numbers).
 *
 * HOW TO TEST:
 *   1. Change AP_SSID and AP_PASSWORD below
 *   2. Run the program
 *   3. On your phone, join the WiFi network AP_SSID with AP_PASSWORD
 *   4. Open a browser and go to http://192.168.4.1
 *   5. Turn the knob and watch the page update
 *
 * LIMITS: up to 16 rows; labels cannot contain commas; each command is at
 * most 256 characters, so keep labels and values short.
 *
 * @author Amin Mohammadi
 */
public class Example12_WebDashboard {

    static final String AP_SSID = "EECS1021_PICO2W";  // max 32 characters, no commas
    static final String AP_PASSWORD = "eecs1021";      // min 8 characters ("" = open network)
    static final int SENSOR_PIN = 26;
    static final int RUN_SECONDS = 120;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        boolean apStarted = false;
        try {
            System.out.println("=== EECS 1021 - Example 12: Your Own Web Page ===\n");

            // STEP 1: Create the WiFi network and start the web server
            System.out.println("[1] Starting Access Point \"" + AP_SSID + "\"...");
            apStarted = pico.wifiAPStart(AP_SSID, AP_PASSWORD);
            if (!apStarted) {
                System.out.println("    Could not start the Access Point. Is this a Pico 2 W?");
                return;
            }
            if (!pico.webServerStart()) {
                return;
            }
            String ip = pico.wifiAPGetIP();

            // STEP 2: Set up the page
            pico.webSetTitle("Knob Monitor");
            pico.webSetRefresh(2);  // phone reloads every 2 seconds

            System.out.println();
            System.out.println("  ------------------------------------------------");
            System.out.println("   1. Join WiFi:  " + AP_SSID);
            System.out.println("      Password:   " + (AP_PASSWORD.isEmpty() ? "(none)" : AP_PASSWORD));
            System.out.println("   2. Open:       http://" + ip);
            System.out.println("  ------------------------------------------------\n");

            // STEP 3: Read the sensor and send the values to the page
            long start = System.currentTimeMillis();
            int updates = 0;
            while (System.currentTimeMillis() - start < RUN_SECONDS * 1000L) {
                int raw = pico.analogRead(SENSOR_PIN);
                double volts = pico.analogReadVoltage(SENSOR_PIN);
                int percent = raw * 100 / 4095;
                updates++;

                pico.webSet("Raw reading", raw);
                pico.webSet("Voltage", String.format("%.2f V", volts));
                pico.webSet("Position", percent + " %");
                pico.webSet("Knob turned up?", percent > 50);
                pico.webSet("Updates sent", updates);
                pico.webSet("Message", "Hello from Java!");

                System.out.printf("    raw=%4d  %.2f V  %3d %%%n", raw, volts, percent);
                pico.sleep(1000);
            }

            System.out.println("\nTime is up.");
        } finally {
            // Remove our rows so the next program starts with the default page
            pico.webClear();
            // Stopping the Access Point also stops the web server
            if (apStarted) {
                pico.wifiAPStop();
            }
            pico.disconnect();
        }
    }
}
