/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 02: Onboard LED
 * ==========================================================================
 *
 * Control the small LED that is built into the Pico board.
 *
 * WHAT YOU WILL LEARN:
 *   - Turning the LED on and off from Java
 *   - Toggling the LED in a loop
 *   - Letting the Pico blink the LED by itself while Java does other work
 *   - Reading the LED state back from the Pico
 *
 * WIRING:
 *   Nothing extra - the LED is on the board.
 *
 * HOW TO TEST:
 *   Run this program and watch the LED on the Pico.
 *
 * @author Amin Mohammadi
 */
public class Example02_LED {

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        try {
            System.out.println("=== EECS 1021 - Example 02: Onboard LED ===\n");

            // PART 1: On and off
            System.out.println("[1] LED ON for 1 second...");
            pico.ledOn();
            System.out.println("    State reported by Pico: " + pico.getLedState());
            pico.sleep(1000);

            System.out.println("[2] LED OFF for 1 second...");
            pico.ledOff();
            System.out.println("    State reported by Pico: " + pico.getLedState());
            pico.sleep(1000);

            // PART 2: Java controls the timing - toggle 10 times
            System.out.println("[3] Toggling 10 times (Java controls the timing)...");
            for (int i = 0; i < 10; i++) {
                pico.ledToggle();
                pico.sleep(200);
            }

            // PART 3: The Pico controls the timing - Java is free to do other things
            System.out.println("[4] Pico blinks by itself every 250 ms for 3 seconds...");
            pico.ledBlink(250);
            System.out.println("    State reported by Pico: " + pico.getLedState());
            for (int second = 1; second <= 3; second++) {
                pico.sleep(1000);
                System.out.println("    Java is doing other work... " + second + "s");
            }

            // PART 4: Morse code "SOS" (... --- ...)
            System.out.println("[5] Sending SOS in Morse code...");
            int dot = 150;
            String sos = "...---...";
            for (char symbol : sos.toCharArray()) {
                pico.ledOn();
                pico.sleep(symbol == '.' ? dot : dot * 3);
                pico.ledOff();
                pico.sleep(dot);
            }

            System.out.println("\nDone!");
        } finally {
            pico.ledOff();
            pico.disconnect();
        }
    }
}
