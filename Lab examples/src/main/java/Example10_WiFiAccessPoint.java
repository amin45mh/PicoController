/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 10: WiFi Access Point and Web Dashboard
 * ==========================================================================
 *
 * The Pico 2 W can create its OWN WiFi network (an "Access Point"), just like
 * a home router. Phones and laptops connect to it directly - no internet or
 * router needed. The Pico then serves a live web page with sensor readings.
 *
 * WHAT YOU WILL LEARN:
 *   - Starting and stopping a WiFi Access Point
 *   - Getting the Pico's IP address and the number of connected devices
 *   - Starting the built-in web server (IoT Weather Station page)
 *
 * REQUIRES: Pico 2 W (the "W" has the WiFi chip).
 *
 * WIRING:
 *   DHT11 (optional, for real readings on the web page):
 *     VCC -> 3V3, DATA -> GP16, GND -> GND
 *   Without a DHT11 the page still works and shows "N/A".
 *
 * HOW TO TEST:
 *   1. Change AP_SSID and AP_PASSWORD below (use your own name/student number)
 *   2. Run the program
 *   3. On your phone, join the WiFi network AP_SSID with AP_PASSWORD
 *      (your phone may warn "no internet" - stay connected anyway)
 *   4. Open a browser and go to http://192.168.4.1
 *   The program runs for 2 minutes and shows how many devices are connected.
 *
 * @author Amin Mohammadi
 */
public class Example10_WiFiAccessPoint {

    static final String AP_SSID = "EECS1021_PICO2W";  // max 32 characters, no commas
    static final String AP_PASSWORD = "eecs1021";      // min 8 characters ("" = open network)
    static final int DHT_PIN = 16;
    static final int RUN_SECONDS = 120;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        boolean dhtAttached = false;
        boolean apStarted = false;
        try {
            System.out.println("=== EECS 1021 - Example 10: WiFi Access Point ===\n");

            // STEP 1 (optional): Attach the DHT11 so the web page shows real data.
            //         Attaching always succeeds, so a test reading checks the sensor is there.
            System.out.println("[1] Looking for a DHT11 on GP" + DHT_PIN + " (optional)...");
            dhtAttached = pico.dhtAttach(DHT_PIN);
            boolean dhtWorking = dhtAttached && pico.dhtRead() != null;
            System.out.println(dhtWorking ? "    DHT11 ready" : "    No DHT11 found - the page will show N/A");

            // STEP 2: Create the WiFi network (this can take a few seconds)
            System.out.println("[2] Starting Access Point \"" + AP_SSID + "\"...");
            apStarted = pico.wifiAPStart(AP_SSID, AP_PASSWORD);
            if (!apStarted) {
                System.out.println("    Could not start the Access Point. Is this a Pico 2 W?");
                return;
            }
            String ip = pico.wifiAPGetIP();
            System.out.println("    Access Point running at " + ip);

            // STEP 3: Start the web server on port 80
            System.out.println("[3] Starting web server...");
            if (!pico.webServerStart()) {
                return;
            }

            System.out.println();
            System.out.println("  ------------------------------------------------");
            System.out.println("   1. Join WiFi:  " + AP_SSID);
            System.out.println("      Password:   " + (AP_PASSWORD.isEmpty() ? "(none)" : AP_PASSWORD));
            System.out.println("   2. Open:       http://" + ip);
            System.out.println("  ------------------------------------------------\n");

            // STEP 4: Every 5 seconds, show how many devices are connected
            //         Status format: "ACTIVE,<ssid>,<ip>,<number of devices>"
            int lastCount = -1;
            for (int elapsed = 0; elapsed < RUN_SECONDS; elapsed += 5) {
                String status = pico.wifiAPStatus();
                if (status != null && status.startsWith("ACTIVE")) {
                    int count = Integer.parseInt(status.split(",")[3]);
                    if (count != lastCount) {
                        System.out.println("    Devices connected: " + count);
                        lastCount = count;
                    }
                    // LED on = someone is connected
                    if (count > 0) pico.ledOn(); else pico.ledOff();
                }
                pico.sleep(5000);
            }

            System.out.println("\nTime is up.");
        } finally {
            // Stopping the Access Point also stops the web server
            if (apStarted) {
                pico.wifiAPStop();
            }
            if (dhtAttached) {
                pico.dhtDetach();
            }
            pico.ledOff();
            pico.disconnect();
        }
    }
}
