package com.restaurant.kitchen.cli;

import com.restaurant.kitchen.service.KitchenFacade;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Mutfak modülünü diğer modüller olmadan çalıştırmak için geliştirme girişi.
 * Tam uygulamanın girişi {@code com.restaurant.app.Main}'dir.
 *
 * <pre>java -cp target/classes com.restaurant.kitchen.cli.KitchenCliDemo</pre>
 */
public final class KitchenCliDemo {

    private KitchenCliDemo() {
    }

    public static void main(String[] args) {
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Scanner input = new Scanner(System.in, StandardCharsets.UTF_8);
        new KitchenCliHandler(new KitchenFacade()).run(input, output);
    }
}
