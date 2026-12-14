/**
 * ==========================================================================
 *  EECS 1021 - EXAMPLE 01: Connecting to the Pico
 * ==========================================================================
 *
 * Start here! This example checks that your computer can talk to the Pico.
 *
 * WHAT YOU WILL LEARN:
 *   - How to list the serial ports on your computer
 *   - How to connect to and disconnect from the Pico
 *   - How to ask the Pico for its firmware version and command list
 *
 * WIRING:
 *   Nothing extra - just plug the Pico into your computer with a USB cable.
 *
 * HOW TO TEST:
 *   1. Upload pico_serial_bridge_V3.0.ino to the Pico with the Arduino IDE (once)
 *   2. Close the Arduino Serial Monitor (only one program can use the port)
 *   3. Run this program
 *
 * TROUBLESHOOTING:
 *   - "Could not find Pico": check the USB cable (some cables are charge-only)
 *     and make sure the Arduino Serial Monitor is closed.
 *   - Still failing? Use connect("COM3") with the port name printed below.
 *
 * @author Amin Mohammadi
 */
public class Example01_Connection {

    public static void main(String[] args) {
        // STEP 1: Show every serial port the computer can see
        System.out.println("=== EECS 1021 - Example 01: Connection ===\n");
        PicoController.listPorts();
        System.out.println();

        // STEP 2: Connect (the library tries each port until the Pico answers)
        PicoController pico = new PicoController();
        boolean connected = pico.connect();
        //   Alternative: choose the port yourself using a name printed by listPorts() above:
        //       boolean connected = pico.connect("COM3");                   // Windows (the number varies)
        //       boolean connected = pico.connect("/dev/ttyACM0");           // Linux (the number varies)
        //       boolean connected = pico.connect("/dev/cu.usbmodem1101");  // macOS (the number varies)


        // connect() returns false if no Pico answered
        if (!connected) {
            System.out.println("Could not connect. Is the firmware uploaded?");
            return;
        }

        try {
            // STEP 3: PING checks that the Pico is responding
            System.out.println("Ping: " + (pico.ping() ? "Pico answered!" : "no answer"));

            // STEP 4: Ask the Pico which firmware it is running
            System.out.println("Firmware: " + pico.getInfo());

            // STEP 5: Print every command the firmware understands
            System.out.println("\n" + pico.getHelp());
        } finally {
            // Always disconnect so other programs can use the port
            pico.disconnect();
        }
    }
}
