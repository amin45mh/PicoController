/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 11: MQTT Broker and Publishing
 * ==========================================================================
 *
 * MQTT is the messaging system used by most IoT devices. It works like a
 * group chat with channels called TOPICS:
 *   - A BROKER is the central server that delivers messages
 *   - PUBLISHERS send messages to a topic (e.g., "eecs1021/temperature")
 *   - SUBSCRIBERS receive every message on the topics they follow
 *     ("eecs1021/#" means every topic that starts with "eecs1021/")
 *
 * Here the Pico 2 W is the broker. Your Java program publishes through it,
 * and your phone or laptop subscribes.
 *
 * WHAT YOU WILL LEARN:
 *   - Starting the WiFi Access Point and the MQTT broker
 *   - Publishing your own messages to topics
 *   - Letting the Pico auto-publish DHT11 readings
 *   - Checking the broker status (connected clients and subscriptions)
 *
 * REQUIRES: Pico 2 W.
 *
 * WIRING:
 *   DHT11 (optional): VCC -> 3V3, DATA -> GP16, GND -> GND
 *
 * HOW TO TEST:
 *   1. Change AP_SSID and AP_PASSWORD below, then run the program
 *   2. Join the WiFi network AP_SSID with your phone or laptop
 *   3. In an MQTT client app, connect to broker 192.168.4.1, port 1883
 *      (no username or password), and subscribe to:  eecs1021/#
 *      - Laptop: "MQTT Explorer", or the command line:
 *            mosquitto_sub -h 192.168.4.1 -t "eecs1021/#" -v
 *      - Phone: any free "MQTT client" app
 *   4. Watch the messages arrive. The program runs for 2 minutes.
 *
 * @author Amin Mohammadi
 */
public class Example11_MQTT {

    static final String AP_SSID = "EECS1021_MyName";
    static final String AP_PASSWORD = "eecs1021";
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
            System.out.println("=== EECS 1021 - Example 11: MQTT ===\n");

            // STEP 1: The broker needs the WiFi Access Point to be running first
            System.out.println("[1] Starting Access Point \"" + AP_SSID + "\"...");
            apStarted = pico.wifiAPStart(AP_SSID, AP_PASSWORD);
            if (!apStarted) {
                System.out.println("    Could not start the Access Point. Is this a Pico 2 W?");
                return;
            }
            String ip = pico.wifiAPGetIP();

            // STEP 2: Start the MQTT broker on port 1883
            System.out.println("[2] Starting MQTT broker...");
            if (!pico.mqttStart()) {
                return;
            }

            // STEP 3 (optional): Let the Pico publish DHT11 readings by itself every 5 s
            //         Topics: eecs1021/temperature and eecs1021/humidity
            //         Attaching always succeeds, so a test reading checks the sensor is there.
            System.out.println("[3] Looking for a DHT11 for auto-publishing (optional)...");
            dhtAttached = pico.dhtAttach(DHT_PIN);
            if (dhtAttached && pico.dhtRead() != null) {
                pico.mqttAutoStart(5000);
                System.out.println("    Pico auto-publishes temperature and humidity every 5 s");
            } else {
                System.out.println("    No DHT11 found - skipping auto-publish");
            }

            System.out.println();
            System.out.println("  ------------------------------------------------");
            System.out.println("   1. Join WiFi:   " + AP_SSID + "  (password " + AP_PASSWORD + ")");
            System.out.println("   2. Broker:      " + ip + "  port 1883");
            System.out.println("   3. Subscribe:   eecs1021/#");
            System.out.println("  ------------------------------------------------\n");

            // STEP 4: Publish our own messages every 3 seconds
            pico.mqttPublish("eecs1021/status", "Java program started");
            boolean ledOn = false;
            int count = 0;

            for (int elapsed = 0; elapsed < RUN_SECONDS; elapsed += 3) {
                count++;
                ledOn = !ledOn;
                if (ledOn) pico.ledOn(); else pico.ledOff();

                pico.mqttPublish("eecs1021/counter", String.valueOf(count));
                pico.mqttPublish("eecs1021/led", ledOn ? "ON" : "OFF");

                // Status format: "RUNNING,<clients>,<subscriptions>,AUTO_ON|AUTO_OFF"
                String status = pico.mqttStatus();
                if (status != null && status.startsWith("RUNNING")) {
                    String[] parts = status.split(",");
                    System.out.printf("    Published counter=%d, led=%s   (clients: %s, subscriptions: %s)%n",
                            count, ledOn ? "ON" : "OFF", parts[1], parts[2]);
                }

                pico.sleep(3000);
            }

            pico.mqttPublish("eecs1021/status", "Java program finished");
            System.out.println("\nTime is up.");
        } finally {
            // Stopping the Access Point also stops the MQTT broker and auto-publishing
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
