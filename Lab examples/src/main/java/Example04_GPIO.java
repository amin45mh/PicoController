/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 04: GPIO - External LED and Push Button
 * ==========================================================================
 *
 * GPIO (General Purpose Input/Output) pins can be OUTPUTS (drive an LED) or
 * INPUTS (read a button).
 *
 * WHAT YOU WILL LEARN:
 *   - Setting a pin as OUTPUT and writing HIGH (3.3V) / LOW (0V)
 *   - Setting a pin as INPUT_PULLUP and reading a button
 *   - Detecting a button "press" (a change from released to pressed)
 *
 * WIRING:
 *   External LED:
 *     GP15 -> 220 ohm resistor -> LED long leg (+)
 *     LED short leg (-) -> GND
 *   Push button:
 *     GP14 -> one side of the button
 *     Other side of the button -> GND
 *     (No resistor needed: INPUT_PULLUP uses the Pico's internal resistor.
 *      The pin reads HIGH when released and LOW when pressed.)
 *
 * HOW TO TEST:
 *   Run the program, watch the LED blink, then press the button to toggle
 *   the LED. The program stops after 5 presses or 30 seconds.
 *
 * @author Amin Mohammadi
 */
public class Example04_GPIO {

    static final int LED_PIN = 15;
    static final int BUTTON_PIN = 14;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        try {
            System.out.println("=== EECS 1021 - Example 04: GPIO ===\n");

            // STEP 1: Configure the pins
            pico.setPinOutput(LED_PIN);
            pico.setPinInputPullup(BUTTON_PIN);

            // PART 1: OUTPUT - blink the external LED 5 times
            System.out.println("[1] Blinking external LED on GP" + LED_PIN + "...");
            for (int i = 0; i < 5; i++) {
                pico.digitalWrite(LED_PIN, true);   // HIGH = 3.3V = LED on
                pico.sleep(300);
                pico.digitalWrite(LED_PIN, false);  // LOW = 0V = LED off
                pico.sleep(300);
            }

            // PART 2: INPUT - press the button to toggle the LED
            System.out.println("[2] Press the button on GP" + BUTTON_PIN + " to toggle the LED");
            System.out.println("    (stops after 5 presses or 30 seconds)");

            boolean ledOn = false;
            boolean wasPressed = false;
            int presses = 0;
            long endTime = System.currentTimeMillis() + 30_000;

            while (presses < 5 && System.currentTimeMillis() < endTime) {
                // With INPUT_PULLUP, a pressed button reads LOW (false)
                boolean isPressed = !pico.digitalRead(BUTTON_PIN);

                // React only to the moment the button goes from released to pressed
                if (isPressed && !wasPressed) {
                    presses++;
                    ledOn = !ledOn;
                    pico.digitalWrite(LED_PIN, ledOn);
                    System.out.println("    Press #" + presses + " -> LED " + (ledOn ? "ON" : "OFF"));
                }
                wasPressed = isPressed;

                pico.sleep(30);  // Short pause also filters button "bounce"
            }

            System.out.println("\nDone!");
        } finally {
            pico.digitalWrite(LED_PIN, false);
            pico.disconnect();
        }
    }
}
