package demo;

import java.util.Scanner;

/**
 * A long-lived app the demo attaches to. It computes a price once per line read
 * from stdin, so the driver can step it deterministically while the engine
 * modifies a variable (debugger) and hot-swaps code into this same JVM.
 */
public class App {

    public static void main(String[] args) {
        var service = new PriceService();
        var input = new Scanner(System.in);
        var iteration = 0;
        while (input.hasNextLine()) {
            input.nextLine();
            iteration++;
            System.out.println("iter=" + iteration + " price=" + service.computePrice(2));
            System.out.flush();
        }
    }
}
