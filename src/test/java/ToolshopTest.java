import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitUntilState;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

class ToolshopTest {

    private static final String HOME_URL = "https://practicesoftwaretesting.com";
    private static final String ADDED_MESSAGE = "Product added to shopping cart.";

    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;

    @BeforeAll
    static void launchBrowser() {
        playwright = Playwright.create();
        // Toolshop publishes its test ids as data-test; they are used only where no semantic locator fits.
        playwright.selectors().setTestIdAttribute("data-test");
        browser = playwright.chromium().launch();
    }

    @AfterAll
    static void closeBrowser() {
        // Null checks keep a failed launch from being masked by a teardown error.
        try {
            if (browser != null) {
                browser.close();
            }
        } finally {
            if (playwright != null) {
                playwright.close();
            }
        }
    }

    // JUnit runs these hooks around every invocation, including each parameterized case.
    @BeforeEach
    void openContext() {
        context = browser.newContext();
        page = context.newPage();
    }

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    // ---- Product search ----

    /** Opens the product from any starting page; the cart survives the navigation home. */
    private void openProduct(String productName) {
        openHome();
        searchFor(productName);
        resultHeading(productName).click();
        assertProductHeading(productName);
    }

    private void openHome() {
        // The load event can stall on this site, so the Search box is the readiness signal.
        page.navigate(HOME_URL, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
        assertThat(searchBox()).isVisible();
    }

    private Locator searchBox() {
        return page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("Search").setExact(true));
    }

    private void searchFor(String productName) {
        searchBox().fill(productName);
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search").setExact(true)).click();
        assertThat(resultHeading(productName)).isVisible();
    }

    private Locator resultHeading(String productName) {
        // Fallback: the results container has no role or name, only this completed-search test id.
        return page.getByTestId("search_completed")
                .getByRole(AriaRole.HEADING, new Locator.GetByRoleOptions().setName(productName).setExact(true));
    }

    // ---- Product page ----

    /** Accepts exactly the product name, optionally followed by the ECO badge text. */
    private void assertProductHeading(String productName) {
        // Playwright runs this as a JavaScript regex, which lacks the Q..E quoting that Pattern.quote emits.
        String escapedName = productName.replaceAll("[\\\\^$.|?*+()\\[\\]{}]", "\\\\$0");
        Pattern heading = Pattern.compile("^\\s*" + escapedName + "(\\s+ECO)?\\s*$");
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(1))).hasText(heading);
    }

    private Locator productQuantity() {
        return page.getByRole(AriaRole.SPINBUTTON, new Page.GetByRoleOptions().setName("Quantity").setExact(true));
    }

    private void increaseQuantity() {
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Increase quantity").setExact(true)).click();
    }

    private void addToCart() {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Add to cart").setExact(true)).click();
        assertThat(addedToast()).isVisible();
    }

    private Locator addedToast() {
        return page.getByRole(AriaRole.ALERT, new Page.GetByRoleOptions().setName(ADDED_MESSAGE).setExact(true));
    }
}
