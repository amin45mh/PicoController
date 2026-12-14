/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 07: SG90 Servo Motor
 * ==========================================================================
 *
 * A servo motor turns to an exact angle between 0 and 180 degrees and holds
 * that position. The SG90 is a small, cheap hobby servo.
 *
 * WHAT YOU WILL LEARN:
 *   - Attaching a servo and moving it to specific angles
 *   - Moving smoothly instead of jumping
 *   - Sweeping back and forth (like a radar or windshield wiper)
 *   - Reading the last angle you commanded
 *
 * WIRING (SG90 has 3 wires):
 *   Brown  (GND)    -> GND
 *   Red    (Power)  -> VBUS (pin 40, 5V from USB)
 *   Orange (Signal) -> GP2
 *
 *   WARNING: a servo can draw a lot of current. If the Pico resets or
 *   disconnects when the servo moves, power the servo from a separate 5V
 *   supply and connect its GND to the Pico's GND.
 *
 * HOW TO TEST:
 *   Run the program and watch the servo horn move.
 *
 * @author Amin Mohammadi
 */
public class Example07_ServoSG90 {

    static final int SERVO_PIN = 2;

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
            System.out.println("=== EECS 1021 - Example 07: SG90 Servo ===\n");

            // STEP 1: Attach - the servo moves to 90 degrees (center)
            System.out.println("[1] Attaching servo on GP" + SERVO_PIN + " (moves to center)...");
            attached = pico.servoAttach(SERVO_PIN);
            if (!attached) {
                System.out.println("Could not attach the servo.");
                return;
            }
            pico.sleep(1000);

            // PART 1: Jump to specific angles
            System.out.println("[2] Jumping to 0, 90 and 180 degrees...");
            int[] angles = {0, 90, 180, 90};
            for (int angle : angles) {
                pico.servoWrite(angle);
                System.out.println("    Commanded angle: " + pico.servoRead() + " degrees");
                pico.sleep(800);   // give the servo time to get there
            }

            // PART 2: Smooth movement, 1 degree at a time
            System.out.println("[3] Moving smoothly to 0 degrees...");
            pico.servoSmoothMove(0, 10);
            System.out.println("[4] Moving smoothly to 180 degrees (slower)...");
            pico.servoSmoothMove(180, 20);

            // PART 3: Radar-style sweep between 45 and 135 degrees
            System.out.println("[5] Sweeping between 45 and 135 degrees 3 times...");
            for (int i = 0; i < 3; i++) {
                pico.servoSweep(45, 135, 8);
                pico.servoSmoothMove(45, 8);
            }

            // PART 4: Back to center
            System.out.println("[6] Returning to center...");
            pico.servoSmoothMove(90, 10);

            System.out.println("\nDone!");
        } finally {
            // Detach so the servo stops holding its position (saves power, no jitter)
            if (attached) {
                pico.servoDetach();
            }
            pico.disconnect();
        }
    }
}
