import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import com.microsoft.playwright.options.WaitUntilState;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ToolshopTest {

    private static final String HOME_URL = "https://practicesoftwaretesting.com";
    private static final String ADDED_MESSAGE = "Product added to shopping cart.";
    // The live site can respond slowly, and its add toast outlasts Playwright's 5-second default.
    private static final double ASSERTION_TIMEOUT_MS = 15_000;
    private static final Pattern MONEY = Pattern.compile("\\$(\\d{1,3}(?:,\\d{3})+|\\d+)(\\.\\d{2})");

    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;

    @BeforeAll
    static void launchBrowser() {
        PlaywrightAssertions.setDefaultAssertionTimeout(ASSERTION_TIMEOUT_MS);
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

    @Test
    @DisplayName("T1: guest checks out two products with cash on delivery")
    void guestChecksOutTwoProductsWithCashOnDelivery() {
        openProduct("Adjustable Wrench");
        assertThat(productQuantity()).hasValue("1");
        increaseQuantity();
        assertThat(productQuantity()).hasValue("2");
        addToCart();

        openProduct("Safety Goggles");
        assertThat(productQuantity()).hasValue("1");
        addToCart();
        assertThat(cartLink()).hasText("3");

        openCart();
        assertThat(rowQuantity(cartRow("Adjustable Wrench"))).hasValue("2");
        assertThat(rowQuantity(cartRow("Safety Goggles"))).hasValue("1");
        BigDecimal wrenchTotal = assertLineTotal(cartRow("Adjustable Wrench"));
        BigDecimal gogglesTotal = assertLineTotal(cartRow("Safety Goggles"));
        BigDecimal expectedTotal = wrenchTotal.add(gogglesTotal);
        // The summary can update after the rows do, so wait for it before reading it once.
        assertThat(cartTotal()).hasText(formatMoney(expectedTotal));
        BigDecimal actualTotal = parseMoney(cartTotal().innerText());
        assertEquals(0, expectedTotal.compareTo(actualTotal),
                () -> "Cart total: expected " + expectedTotal + " but the summary shows " + actualTotal);

        proceedFromCart();
        assertThat(guestTab()).isVisible();
        openGuestForm();
        submitGuestDetails("casey.tester@example.com", "Casey", "Tester");
        assertThat(guestConfirmation())
                .hasText("Continuing as guest: Casey Tester (casey.tester@example.com)");

        proceedFromGuestConfirmation();
        assertThat(stepHeading("Billing Address")).isVisible();
        fillBillingAddress("United States of America (the)", "99163", "12");

        proceedFromBilling();
        assertThat(stepHeading("Payment")).isVisible();
        paymentMethod().selectOption(new SelectOption().setLabel("Cash on Delivery"));
        assertThat(paymentMethod()).hasValue("cash-on-delivery");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Check payment").setExact(true)).click();
        assertThat(page.getByText("Payment was successful")).isVisible();
    }

    @Test
    @DisplayName("T2: changes a cart quantity and removes the item")
    void changesQuantityAndRemovesCartItem() {
        openProduct("Sledgehammer");
        assertThat(productQuantity()).hasValue("1");
        addToCart();

        openCart();
        assertThat(rowQuantity(cartRow("Sledgehammer"))).hasValue("1");

        rowQuantity(cartRow("Sledgehammer")).fill("3");
        // The cart saves the new quantity when the field loses focus.
        rowQuantity(cartRow("Sledgehammer")).press("Tab");
        assertThat(toast("Product quantity updated.")).isVisible();
        assertThat(rowQuantity(cartRow("Sledgehammer"))).hasValue("3");

        BigDecimal unitPrice = parseMoney(rowUnitPrice(cartRow("Sledgehammer")).innerText());
        BigDecimal expectedLine = unitPrice.multiply(new BigDecimal("3"));
        assertThat(rowLineTotal(cartRow("Sledgehammer"))).hasText(formatMoney(expectedLine));
        // The summary updates later than the line total, so it needs its own wait.
        assertThat(cartTotal()).hasText(formatMoney(expectedLine));

        BigDecimal displayedLine = parseMoney(rowLineTotal(cartRow("Sledgehammer")).innerText());
        BigDecimal displayedTotal = parseMoney(cartTotal().innerText());
        assertEquals(0, expectedLine.compareTo(displayedLine),
                () -> "Line total: expected " + expectedLine + " but the row shows " + displayedLine);
        assertEquals(0, displayedLine.compareTo(displayedTotal),
                () -> "Cart total: expected " + displayedLine + " but the summary shows " + displayedTotal);

        removeButton(cartRow("Sledgehammer")).click();
        assertThat(page.getByText("The cart is empty. Nothing to display.",
                new Page.GetByTextOptions().setExact(true))).isVisible();
    }

    @ParameterizedTest(name = "{3}")
    @DisplayName("T3: rejects invalid guest details")
    @CsvSource({
        "'', Casey, Tester, Email is required",
        "jane.doe.example.com, Casey, Tester, Email format is invalid",
        "casey.tester@example.com, '', Tester, First name is required",
        "casey.tester@example.com, Casey, '', Last name is required"
    })
    void rejectsInvalidGuestDetails(String email, String firstName, String lastName, String expectedError) {
        openProduct("Combination Pliers");
        assertThat(productQuantity()).hasValue("1");
        addToCart();
        openCart();
        proceedFromCart();
        openGuestForm();

        submitGuestDetails(email, firstName, lastName);
        // Checked first: the form is visible before submission, so only the error shows the site responded.
        assertThat(guestForm().getByText(expectedError, new Locator.GetByTextOptions().setExact(true))).isVisible();
        assertThat(guestForm()).isVisible();
        assertThat(guestConfirmation()).isHidden();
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
        // Searching before the initial list arrives lets that slower response overwrite the search results.
        // Wait for a product link, because other level-5 headings appear before any products do.
        Locator productHeading = page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setLevel(5));
        assertThat(page.getByRole(AriaRole.LINK)
                .filter(new Locator.FilterOptions().setHas(productHeading)).first()).isVisible();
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
        // Playwright runs this as a JavaScript regex, which does not support Pattern.quote's output.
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
        return toast(ADDED_MESSAGE);
    }

    private Locator toast(String message) {
        return page.getByRole(AriaRole.ALERT, new Page.GetByRoleOptions().setName(message).setExact(true));
    }

    // ---- Cart ----

    /** The navigation link to the cart; its only text is the item-count badge. */
    private Locator cartLink() {
        return page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("cart").setExact(true));
    }

    private void openCart() {
        assertThat(addedToast()).isHidden();
        cartLink().click();
        assertThat(cartTable()).isVisible();
    }

    private Locator cartTable() {
        return page.getByRole(AriaRole.TABLE).filter(new Locator.FilterOptions().setHas(
                page.getByRole(AriaRole.COLUMNHEADER, new Page.GetByRoleOptions().setName("Item").setExact(true))));
    }

    private Locator cartRow(String productName) {
        return rowWithCell(productName);
    }

    private Locator rowWithCell(String cellName) {
        return cartTable().getByRole(AriaRole.ROW).filter(new Locator.FilterOptions().setHas(
                page.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName(cellName).setExact(true))));
    }

    private Locator rowQuantity(Locator row) {
        return row.getByRole(AriaRole.SPINBUTTON);
    }

    private Locator rowUnitPrice(Locator row) {
        // Fallback: the Price cell's only accessible name is its changing amount.
        return row.getByTestId("product-price");
    }

    private Locator rowLineTotal(Locator row) {
        // Fallback: the Total cell's only accessible name is its changing amount.
        return row.getByTestId("line-price");
    }

    private Locator removeButton(Locator row) {
        // CSS fallback: the red control is an icon link with no role, name or test id.
        return row.locator("a.btn-danger");
    }

    private Locator cartTotal() {
        // Fallback: the summary amount's only accessible name is its changing value.
        return rowWithCell("Total").getByTestId("cart-total");
    }

    // ---- Checkout ----

    private void proceedFromCart() {
        checkoutButton("proceed-1").click();
    }

    private Locator checkoutButton(String stepTestId) {
        // Every step's button has the same role and name, so the test id is needed to pin down the step.
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Proceed to checkout").setExact(true))
                .and(page.getByTestId(stepTestId));
    }

    private Locator guestTab() {
        return page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName("Continue as Guest").setExact(true));
    }

    private void openGuestForm() {
        guestTab().click();
        assertThat(guestForm()).isVisible();
    }

    /** The guest tab's panel; the tab and the submit button share a name, so form actions are scoped here. */
    private Locator guestForm() {
        return page.getByRole(AriaRole.TABPANEL).filter(new Locator.FilterOptions().setHas(page.getByRole(
                AriaRole.HEADING, new Page.GetByRoleOptions().setName("Continue as Guest").setExact(true))));
    }

    /** Fills and submits the guest form without judging the outcome, so invalid input can use it too. */
    private void submitGuestDetails(String email, String firstName, String lastName) {
        guestField("Email address *").fill(email);
        guestField("First name *").fill(firstName);
        guestField("Last name *").fill(lastName);
        guestForm().getByRole(AriaRole.BUTTON,
                new Locator.GetByRoleOptions().setName("Continue as Guest").setExact(true)).click();
    }

    private Locator guestField(String label) {
        return guestForm().getByRole(AriaRole.TEXTBOX,
                new Locator.GetByRoleOptions().setName(label).setExact(true));
    }

    private Locator guestConfirmation() {
        return page.getByRole(AriaRole.PARAGRAPH)
                .filter(new Locator.FilterOptions().setHasText("Continuing as guest"));
    }

    private void proceedFromGuestConfirmation() {
        checkoutButton("proceed-2-guest").click();
    }

    private Locator stepHeading(String stepName) {
        return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(stepName).setExact(true));
    }

    private void fillBillingAddress(String country, String postalCode, String houseNumber) {
        page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName("Country").setExact(true))
                .selectOption(new SelectOption().setLabel(country));
        billingField("Postal code").fill(postalCode);
        billingField("House number").fill(houseNumber);
        // Leaving the field, as a user would, commits the value that the address lookup uses.
        billingField("House number").press("Tab");

        // The site generates these demo values, so only require that each one is filled in.
        Pattern nonBlank = Pattern.compile("\\S");
        assertThat(billingField("Street")).hasValue(nonBlank);
        assertThat(billingField("City")).hasValue(nonBlank);
        assertThat(billingField("State")).hasValue(nonBlank);
    }

    private Locator billingField(String label) {
        return page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName(label).setExact(true));
    }

    private void proceedFromBilling() {
        checkoutButton("proceed-3").click();
    }

    private Locator paymentMethod() {
        return page.getByRole(AriaRole.COMBOBOX,
                new Page.GetByRoleOptions().setName("Payment Method").setExact(true));
    }

    // ---- Money ----

    /** Parses displayed amounts such as "$20.33", allowing surrounding whitespace and comma grouping. */
    private static BigDecimal parseMoney(String displayed) {
        String text = displayed == null ? "" : displayed.replace('\u00a0', ' ').strip();
        if (!MONEY.matcher(text).matches()) {
            throw new IllegalArgumentException(
                    "Expected a dollar amount like $20.33 or $1,234.56 but the page showed: \"" + displayed + "\"");
        }
        return new BigDecimal(text.substring(1).replace(",", ""));
    }

    /** Formats an amount the way the cart displays it, such as "$53.25" or "$1,757.25". */
    private static String formatMoney(BigDecimal amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    /** Checks unit price x quantity against the displayed line total and returns the computed amount. */
    private BigDecimal assertLineTotal(Locator row) {
        assertThat(rowQuantity(row)).hasValue(Pattern.compile("^[1-9]\\d*$"));
        BigDecimal quantity = new BigDecimal(rowQuantity(row).inputValue());
        BigDecimal unitPrice = parseMoney(rowUnitPrice(row).innerText());
        BigDecimal displayed = parseMoney(rowLineTotal(row).innerText());
        BigDecimal computed = unitPrice.multiply(quantity);
        // compareTo ignores scale, so 40.6 and 40.60 count as equal.
        assertEquals(0, computed.compareTo(displayed),
                () -> unitPrice + " x " + quantity + " = " + computed + " but the line total shows " + displayed);
        return computed;
    }
}
