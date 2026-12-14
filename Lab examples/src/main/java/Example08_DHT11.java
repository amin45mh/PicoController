/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 08: DHT11 Temperature & Humidity Sensor
 * ==========================================================================
 *
 * The DHT11 measures temperature (0-50 C, +/-2 C) and relative humidity
 * (20-90%, +/-5%). It is slow: read it at most once every 2 seconds.
 *
 * WHAT YOU WILL LEARN:
 *   - Attaching the sensor and reading temperature and humidity together
 *   - Reading only one value
 *   - Handling failed readings (the DHT11 sometimes misses a reading)
 *   - Computing simple statistics (min, max, average)
 *
 * WIRING (3-pin DHT11 module):
 *   VCC (+)  -> 3V3 (pin 36)
 *   DATA (S) -> GP16
 *   GND (-)  -> GND
 *   (A bare 4-pin DHT11 also needs a 10k resistor between DATA and VCC.)
 *
 * HOW TO TEST:
 *   Run the program. Breathe on the sensor or hold it in your hand and
 *   watch the humidity and temperature rise. Takes 10 readings (~25 s).
 *
 * @author Amin Mohammadi
 */
public class Example08_DHT11 {

    static final int DHT_PIN = 16;
    static final int READINGS = 10;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        boolean attached = false;
        try {
            System.out.println("=== EECS 1021 - Example 08: DHT11 ===\n");

            // STEP 1: Attach (takes about 1 second while the sensor starts up)
            System.out.println("[1] Attaching DHT11 on GP" + DHT_PIN + "...");
            attached = pico.dhtAttach(DHT_PIN);
            if (!attached) {
                System.out.println("Could not attach the DHT11.");
                return;
            }

            // PART 1: Read temperature and humidity together
            System.out.println("[2] Taking " + READINGS + " readings, 2.5 seconds apart...\n");
            float minTemp = Float.MAX_VALUE, maxTemp = -Float.MAX_VALUE, sumTemp = 0;
            float sumHumidity = 0;
            int good = 0;

            for (int i = 1; i <= READINGS; i++) {
                float[] data = pico.dhtRead();   // [0] = temperature, [1] = humidity

                if (data == null) {
                    System.out.println("    #" + i + ": read failed (this happens sometimes)");
                } else {
                    float temp = data[0];
                    float humidity = data[1];
                    System.out.printf("    #%d: %.1f C  (%.1f F)  |  %.1f %% humidity%n",
                            i, temp, temp * 9 / 5 + 32, humidity);

                    minTemp = Math.min(minTemp, temp);
                    maxTemp = Math.max(maxTemp, temp);
                    sumTemp += temp;
                    sumHumidity += humidity;
                    good++;
                }
                pico.sleep(2500);
            }

            // PART 2: Statistics
            if (good > 0) {
                System.out.println("\n[3] Summary of " + good + " good readings:");
                System.out.printf("    Temperature: min %.1f C, max %.1f C, average %.1f C%n",
                        minTemp, maxTemp, sumTemp / good);
                System.out.printf("    Humidity:    average %.1f %%%n", sumHumidity / good);
            }

            // PART 3: Read one value at a time (returns NaN if the read fails)
            System.out.println("\n[4] Reading values separately:");
            float temp = pico.dhtGetTemperature();
            pico.sleep(2000);
            float humidity = pico.dhtGetHumidity();
            System.out.println("    Temperature: " + (Float.isNaN(temp) ? "read failed" : temp + " C"));
            System.out.println("    Humidity:    " + (Float.isNaN(humidity) ? "read failed" : humidity + " %"));

            System.out.println("\nDone!");
        } finally {
            if (attached) {
                pico.dhtDetach();
            }
            pico.disconnect();
        }
    }
}
