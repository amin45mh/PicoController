/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 05: Analog Input (Potentiometer)
 * ==========================================================================
 *
 * Digital pins only see HIGH or LOW. Analog pins measure any voltage between
 * 0V and 3.3V. The Pico converts that voltage to a number from 0 to 4095.
 *
 * WHAT YOU WILL LEARN:
 *   - Reading a raw analog value (0-4095)
 *   - Converting it to volts and to a percentage
 *   - Smoothing noisy readings by averaging
 *
 * WIRING (10k potentiometer, 3 legs):
 *   Left leg   -> 3V3 (pin 36)
 *   Middle leg -> GP26 (the only analog pins are GP26, GP27 and GP28)
 *   Right leg  -> GND
 *   Any analog sensor that outputs 0-3.3V (e.g., a light sensor module) also works.
 *
 * HOW TO TEST:
 *   Run the program and turn the knob. A bar graph shows the position.
 *   The program runs for 20 seconds.
 *
 * @author Amin Mohammadi
 */
public class Example05_AnalogInput {

    static final int POT_PIN = 26;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        try {
            System.out.println("=== EECS 1021 - Example 05: Analog Input ===\n");
            System.out.println("Turn the potentiometer on GP" + POT_PIN + " (20 seconds)...\n");

            long endTime = System.currentTimeMillis() + 20_000;
            while (System.currentTimeMillis() < endTime) {
                int raw = averageReading(pico, POT_PIN, 5);
                if (raw < 0) {
                    System.out.println("Read failed");
                    break;
                }

                double volts = raw * 3.3 / 4095;
                int percent = (int) Math.round(raw * 100.0 / 4095);

                System.out.printf("raw %4d | %.2f V | %3d%% |%s%n",
                        raw, volts, percent, bar(percent));
                pico.sleep(200);
            }

            // analogReadVoltage() does the volts conversion for you
            System.out.printf("%nFinal reading: %.2f V%n", pico.analogReadVoltage(POT_PIN));
        } finally {
            pico.disconnect();
        }
    }

    /**
     * Read the pin several times and return the average (reduces noise).
     */
    static int averageReading(PicoController pico, int pin, int samples) {
        int total = 0;
        for (int i = 0; i < samples; i++) {
            int value = pico.analogRead(pin);
            if (value < 0) {
                return -1;
            }
            total += value;
        }
        return total / samples;
    }

    static String bar(int percent) {
        int length = percent / 5;  // 20 characters = 100%
        return "#".repeat(length) + " ".repeat(20 - length) + "|";
    }
}
