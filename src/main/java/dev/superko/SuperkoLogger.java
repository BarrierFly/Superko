package dev.superko;

//? if >=1.19 {
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//?} else {
/*import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
*///?}

/**
 * Minecraft switches its logging backend between 1.16–1.18 (log4j2) and 1.19+
 * (SLF4J). Both expose the same {@code info(String, Object...)} and
 * {@code error(String, Throwable)} calls, so the rest of the mod can use the field
 * without caring which one is present.
 */
public final class SuperkoLogger {
    //? if >=1.19 {
    public static final Logger LOGGER = LoggerFactory.getLogger("Superko");
    //?} else {
    /*public static final Logger LOGGER = LogManager.getLogger("Superko");
    *///?}

    private SuperkoLogger() {
    }
}