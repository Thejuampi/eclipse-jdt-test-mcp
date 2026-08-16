package demo;

/** Trivial business logic used as the live hot-swap / debug target. */
public class PriceService {

    public int computePrice(int qty) {
        return qty * unitPrice();
    }

    public int unitPrice() {
        return 100;
    }
}
