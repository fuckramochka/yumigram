import org.telegram.ui.ProfilePhoneRowState;
import java.util.Objects;

/** Exercises the production helper for each visible-number and anonymous-phone case. */
public final class ProfilePhoneRowStateCheck {
    private static int cases;
    private static void check(String publicPhone, String vcardPhone, String expected, boolean anonymous) {
        String visible = ProfilePhoneRowState.visibleNumber(publicPhone, vcardPhone);
        if (!Objects.equals(visible, expected)) {
            throw new AssertionError("Wrong visible peer phone");
        }
        if (ProfilePhoneRowState.isAnonymousNumber(visible) != anonymous) {
            throw new AssertionError("Wrong anonymous-number state");
        }
        cases++;
    }

    public static void main(String[] args) {
        check(null, null, null, false);
        check("", "", null, false);
        check(null, "380501234567", "380501234567", false);
        check("", "380501234567", "380501234567", false);
        check("380501234567", null, "380501234567", false);
        check("380501234567", "", "380501234567", false);
        check("380501234567", "491234567890", "491234567890", false);
        check("88812345678", null, "88812345678", true);
        check("88812345678", "380501234567", "380501234567", false);
        check("380501234567", "88812345678", "88812345678", true);
        check(null, "88812345678", "88812345678", true);
        check("8881234567", null, "8881234567", false);
        check("888123456789", null, "888123456789", false);
        check("88712345678", null, "88712345678", false);
        check("8881234567x", null, "8881234567x", false);
        // Rebinding one profile after another must not share a mutable anonymous flag.
        check("88812345678", null, "88812345678", true);
        check("380501234567", null, "380501234567", false);
        check(null, null, null, false);
        check("88812345678", null, "88812345678", true);
        System.out.println(cases + " production phone-row states passed.");
    }
}
