package demo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PriceServiceTest {

    @Test
    void computesPriceForQuantity() {
        assertEquals(200, new PriceService().computePrice(2));
    }
}
