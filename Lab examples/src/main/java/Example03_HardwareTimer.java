/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 03: Hardware Timer
 * ==========================================================================
 *
 * The Pico has hardware timers that fire at exact intervals using interrupts.
 * Once started, the timer keeps running on the Pico even while your Java
 * program is busy (or sleeping).
 *
 * WHAT YOU WILL LEARN:
 *   - Starting a timer with an interval and an action (TOGGLE, ON, OFF, NONE)
 *   - Changing the interval and the action while the timer runs
 *   - Reading the timer status back from the Pico
 *
 * WIRING:
 *   Nothing extra - the timer drives the onboard LED.
 *
 * HOW TO TEST:
 *   Run this program and watch the onboard LED change speed.
 *
 * @author Amin Mohammadi
 */
public class Example03_HardwareTimer {

    public static void main(String[] args) {
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself, e.g. pico.connect("COM3") (see Example01)
        if (!connected) {
            System.out.println("Could not connect to the Pico.");
            return;
        }

        try {
            System.out.println("=== EECS 1021 - Example 03: Hardware Timer ===\n");

            // PART 1: TOGGLE every 500 ms = the LED blinks once per second
            System.out.println("[1] Timer: TOGGLE every 500 ms");
            pico.timerStart(500, "TOGGLE");
            printStatus(pico);
            pico.sleep(3000);

            // PART 2: Speed it up without stopping the timer
            System.out.println("[2] Changing interval to 100 ms (faster)");
            pico.timerSetInterval(100);
            printStatus(pico);
            pico.sleep(3000);

            // PART 3: Accelerate step by step
            System.out.println("[3] Accelerating: 400 -> 50 ms");
            for (int interval = 400; interval >= 50; interval -= 50) {
                pico.timerSetInterval(interval);
                System.out.println("    interval = " + pico.getTimerInterval() + " ms");
                pico.sleep(800);
            }

            // PART 4: Change the action - "ON" keeps turning the LED on
            System.out.println("[4] Changing action to ON (LED stays lit)");
            pico.timerSetAction("ON");
            printStatus(pico);
            pico.sleep(2000);

            // PART 5: Stop the timer (the firmware also turns the LED off)
            System.out.println("[5] Stopping timer");
            pico.timerStop();
            System.out.println("    Timer running? " + pico.isTimerRunning());

            System.out.println("\nDone!");
        } finally {
            if (pico.isTimerRunning()) {
                pico.timerStop();
            }
            pico.ledOff();
            pico.disconnect();
        }
    }

    private static void printStatus(PicoController pico) {
        System.out.println("    status = " + pico.timerStatus()
                + "  (interval " + pico.getTimerInterval() + " ms, action " + pico.getTimerAction() + ")");
    }
}
