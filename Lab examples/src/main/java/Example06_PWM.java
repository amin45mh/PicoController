/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 06: PWM - LED Brightness and Buzzer Tones
 * ==========================================================================
 *
 * PWM (Pulse-Width Modulation) switches a pin ON and OFF very quickly.
 * The "duty cycle" is how much of the time the pin is ON:
 *     0 = always OFF,  128 = half the time (50%),  255 = always ON
 * An LED looks dimmer or brighter, and a motor spins slower or faster.
 * Changing the FREQUENCY (cycles per second) changes the pitch of a buzzer.
 *
 * WHAT YOU WILL LEARN:
 *   - Fading an LED with pwmWrite()
 *   - Controlling brightness with a potentiometer (analog in -> PWM out)
 *   - Playing notes on a passive buzzer with pwmSetFrequency()
 *
 * WIRING:
 *   External LED: GP15 -> 220 ohm resistor -> LED (+), LED (-) -> GND
 *   Potentiometer (optional, Part 2): left -> 3V3, middle -> GP26, right -> GND
 *   Passive buzzer (optional, Part 3): GP13 -> buzzer (+), buzzer (-) -> GND
 *
 *   Note: the onboard LED cannot do PWM on the Pico W, so use an external LED.
 *
 * HOW TO TEST:
 *   Run the program and watch the LED fade. Set HAS_POTENTIOMETER and
 *   HAS_BUZZER to true if you wired those parts.
 *
 * @author Amin Mohammadi
 */
public class Example06_PWM {

    static final int LED_PIN = 15;
    static final int POT_PIN = 26;
    static final int BUZZER_PIN = 13;

    static final boolean HAS_POTENTIOMETER = false;
    static final boolean HAS_BUZZER = false;

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        try {
            System.out.println("=== EECS 1021 - Example 06: PWM ===\n");

            // PART 1: Fade the LED in and out 3 times
            System.out.println("[1] Fading LED on GP" + LED_PIN + "...");
            for (int round = 0; round < 3; round++) {
                for (int duty = 0; duty <= 255; duty += 5) {
                    pico.pwmWrite(LED_PIN, duty);
                    pico.sleep(10);
                }
                for (int duty = 255; duty >= 0; duty -= 5) {
                    pico.pwmWrite(LED_PIN, duty);
                    pico.sleep(10);
                }
            }

            // PART 2: The knob controls the brightness for 15 seconds
            if (HAS_POTENTIOMETER) {
                System.out.println("[2] Turn the potentiometer to change brightness (15 seconds)...");
                long endTime = System.currentTimeMillis() + 15_000;
                while (System.currentTimeMillis() < endTime) {
                    int raw = pico.analogRead(POT_PIN);   // 0-4095
                    int duty = raw * 255 / 4095;          // scale to 0-255
                    pico.pwmWrite(LED_PIN, duty);
                    System.out.printf("    knob %4d -> duty %3d (%3d%%)%n", raw, duty, duty * 100 / 255);
                    pico.sleep(100);
                }
            }

            // PART 3: Play a scale - the frequency sets the note, duty 128 = loudest square wave
            if (HAS_BUZZER) {
                System.out.println("[3] Playing a C major scale on GP" + BUZZER_PIN + "...");
                String[] names = {"C4", "D4", "E4", "F4", "G4", "A4", "B4", "C5"};
                int[] notes = {262, 294, 330, 349, 392, 440, 494, 523};
                for (int i = 0; i < notes.length; i++) {
                    System.out.println("    " + names[i] + " = " + notes[i] + " Hz");
                    pico.pwmSetFrequency(notes[i]);
                    pico.pwmWrite(BUZZER_PIN, 128);   // the new frequency applies here
                    pico.sleep(300);
                }
                pico.pwmStop(BUZZER_PIN);
                pico.pwmSetFrequency(1000);           // back to the default
            }

            System.out.println("\nDone!");
        } finally {
            pico.pwmStop(LED_PIN);
            if (HAS_BUZZER) {
                pico.pwmStop(BUZZER_PIN);
            }
            pico.disconnect();
        }
    }
}
