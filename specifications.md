# Toolshop Specifications

## Objective

The system under test is the Practice Software Testing Toolshop, a public demo web shop for tools at <https://practicesoftwaretesting.com>. Shoppers browse products, fill a cart, and check out in four steps: Cart, Sign in (or continue as a guest), Billing Address, and Payment.

Your task is to write Playwright for Java system tests for three use case threads of this site, in the same style as Homework 3.

- Automate the three threads with Playwright for Java and JUnit 5, all in one test class.
- Use a parameterized test for the thread that checks rejected input.
- Compute every expected money amount from the prices shown on the page; never type in a price.
- Check out as a guest only; do not use the site's demo accounts.
- Record a video of about 5 minutes walking through one of your tests.
- Use AI (artificial intelligence) as a step-by-step partner, not a one-shot code generator, and submit your prompts.

Submission: 1 file upload, 40 points.

## Getting Started

There is no starter project. Your tests run against the live site at <https://practicesoftwaretesting.com>, so nothing else needs to be installed.

1. Set up the project. Reuse your Homework 3 project with a new test class, or start a new Maven project with Java 17, Playwright 1.55.0 and JUnit 5.10.2. Do not change the library versions.
2. Walk through every thread by hand first. Open the site in Chrome and follow each thread below with the mouse and keyboard before you automate it. Keep Chrome DevTools open: the Elements panel shows each element and its text, and the Accessibility pane shows its role and accessible name. This is where your locators come from.

### Pages of the Toolshop used in this take-home

| Page | What it does |
| --- | --- |
| Home (product list) | Shows products page by page, with a Search box on the left. |
| Product page | Shows one product with its price, a quantity with Increase and Decrease buttons, and an Add to cart button. |
| Checkout step 1: Cart | Reached with the cart icon at the top right, which also shows how many items are in the cart. Lists each item with quantity, price and line total, then the cart total. |
| Checkout step 2: Sign in | Has two tabs, Sign in and Continue as Guest. Use Continue as Guest. |
| Checkout step 3: Billing Address | Country, postal code and house number; the site fills in street, city and state from the postal code. |
| Checkout step 4: Payment | Payment method and its details, and a Check payment button. |

Do not log in with the site's demo accounts. Everyone in the class shares them, and failed logins can lock them for everyone. Every thread that checks out does so as a guest.

## Use Case Threads

Each thread names the products and values to use. Open a product by searching for its full name and clicking its name in the results. After each Add to cart, you will see "Product added to shopping cart."; wait for it before you move on. In every thread, read prices from the page; the expected amounts are calculated in your test from those prices.

### T1: Guest checks out two products with cash on delivery

1. Open Adjustable Wrench, set the quantity to 2 with the Increase quantity button, and add it to the cart.
2. Open Safety Goggles and add 1 to the cart. You will see the cart icon show 3.
3. Open the cart. Check that each line total equals its price times its quantity, and that the cart total equals the sum of the line totals.
4. Proceed to checkout. On the Continue as Guest tab, enter an email address, a first name and a last name (each name at least 2 characters), and click the Continue as Guest button below the fields. You will see "Continuing as guest" with the name and email you entered. Proceed to checkout.
5. On Billing Address, choose the country United States of America (the), enter postal code 99163 and any house number. Wait until the site has filled in street, city and state; do not type them yourself. The street, city and state the site fills in are made up and will not match the real address for that postal code; this is expected, so leave them as they are. Proceed to checkout.
6. On Payment, choose Cash on Delivery and click Check payment. Check that the page shows "Payment was successful".

### T2: Changing and removing a cart item

1. Add 1 Sledgehammer to the cart and open the cart.
2. Change the quantity in the cart to 3 and move out of the field (press Tab). You will see "Product quantity updated."
3. Check that the line total is 3 times the price and that the cart total equals the line total. The cart total updates a moment after the message appears, so wait until it shows the new amount before you read it.
4. Remove the item with the red button on its row. Check that the page shows "The cart is empty. Nothing to display."

### T3: Invalid guest details are rejected (parameterized)

Add 1 Combination Pliers to the cart, open the cart and proceed to checkout. On the Continue as Guest tab, fill in the three fields and click the Continue as Guest button below the fields. Each case below leaves one value empty or invalid; the others are valid (each name at least 2 characters). For each case, check that the error message is shown and that checkout does not continue (no "Continuing as guest" message). Hint: in @CsvSource, '' passes an empty string.

#### T3 cases

| Invalid value | Error message |
| --- | --- |
| Empty email | Email is required |
| Email jane.doe.example.com (no @) | Email format is invalid |
| Empty first name | First name is required |
| Empty last name | Last name is required |

## Requirements

### 1. Locators

- Use role, label, placeholder and text locators first (getByRole, getByLabel, getByPlaceholder, getByText).
- Use a CSS locator only when the element has no role, label, placeholder or text, and add a one-line comment saying why.
- Clean up anything you record with codegen; recorded code is a starting point, not an answer.

### 2. Assertions

- Use Playwright's assertThat for what is on the page (visible, has text, has value).
- Use JUnit assertions for values you read from the page and calculate (prices, line totals, cart totals).
- Every expected money amount is computed from prices read from the page, never typed in as a constant.
- Every test ends with at least one assertion.

### 3. Independent tests

- Create a new BrowserContext for every test, so every test starts with an empty cart.
- No Thread.sleep. Wait with Playwright assertions and auto-waiting instead.
- Every test must pass when run alone and in any order.

### 4. Test design

- One .java test class for all three threads.
- T3 is a @ParameterizedTest with @CsvSource, one row per case.
- Every test has a @DisplayName that starts with its thread ID (for example "T2: ...") and a descriptive camelCase method name.
- Put repeated steps (open a product, add to cart, check out as a guest, fill the address) in helper methods.

### 5. AI Use and Prompt Log

AI is allowed for the whole take-home, but do not one-shot it. Submit your complete conversations, every prompt in order, in a folder named ai-log.

#### How to get the most out of AI here

Do not paste this whole question and ask for all three threads at once. Work iteratively:

- Walk through the thread on the site yourself and find the elements in the Elements panel.
- Ask about one step or one locator at a time.
- Type and adapt the answer into your own test, run it, and watch where it fails.
- Use the failure message to pick the next small step.

A good first prompt looks something like this:

> "I am writing Playwright for Java tests with JUnit 5 for https://practicesoftwaretesting.com. Give me an empty test class that creates one Browser for all tests and a new BrowserContext and Page for each test, with no test methods yet."

Good follow-up prompts stay small:

- "Write a helper that searches for a product by its full name and opens its product page. Explain each line."
- "Here is the HTML of one element from the Elements panel. Which Playwright locator would you use for it, and why?"
- "My test fails with this Playwright error. What does it mean?"
- "Show me one @ParameterizedTest with @CsvSource for the first T3 case only. Explain each line."

What not to do: "Here is my exam. Write all the tests."

A log with one or two giant prompts will not earn full credit. Do not one-shot the take-home.

#### How to submit your AI conversations

##### Prompt log format by type of AI tool

| If you used | Submit |
| --- | --- |
| AI integrated into IntelliJ | Numbered screenshots (01.png, 02.png, ...) of the whole conversation, zipped into ai-log/intellij-screenshots.zip, or the conversation exported as text. |
| Browser-based AI | The whole conversation exported or copied into a text or Markdown file, such as ai-log/chat-1.md. A share link alone is not enough. |
| Several tools or conversations | One file or zip per conversation, numbered in order, such as ai-log/01-browser-chat.md. |
| No AI at all | A file ai-log/no-ai.txt saying that you did not use AI. |

Submit the conversations as they happened. Do not edit or remove prompts, including the ones that did not work.

### 6. Video

- Record a video of about 5 minutes (MP4) walking through one of your tests and showing that you understand it.
- Show at least some of the locators you used in the Chrome DevTools Elements panel.
- End with a run of all your tests.
- The video makes your zip large, so uploading it takes longer than usual. Plan for it within your 24 hours.

## Testing tips (very important)

Let the site fill in the address. On Billing Address, the site looks up street, city and state as soon as country, postal code and house number are filled, and it can overwrite anything typed there earlier. Fill in country, postal code and house number, then wait until street, city and state have values. The values are made up and will not match the real address for that postal code; this is expected, so leave them as they are.

Some product names carry a badge. On the product page of an eco-rated product (for example Safety Goggles), an ECO badge sits inside the heading with the product name, so the heading reads "Safety Goggles ECO". A locator that expects the heading to be exactly the product name will not find it.

Pop-up messages can cover the cart icon. After Add to cart and other actions, a message pops up at the top right for a few seconds and can sit on top of the cart icon. Wait for it to close before clicking the icon, or open the cart page another way.

## Submission Details

Submit one .zip file containing:

- your test class (the .java file) for T1 to T3;
- the ai-log folder;
- your video (MP4).

Because of the video, the zip is large and the upload takes longer than usual. Start the upload well before your 24 hours end, and make sure it has finished before you leave the page.

## Grading

### Points breakdown

| Criterion | What we look for | Points |
| --- | --- | --- |
| Working submission | The test class compiles and the tests run; one test class with tests for the three threads | 10 |
| T1 Guest checkout | Line totals and cart total checked against prices read from the page; guest checkout through Billing Address completed; payment success message checked; Requirements 1 to 4 followed | 10 |
| T2 Changing and removing a cart item | Line total and cart total checked after the quantity change; empty cart checked after removal; Requirements 1 to 4 followed | 5 |
| T3 Invalid guest details | Parameterized; every case checks its error message and that checkout does not continue; Requirements 1 to 4 followed | 5 |
| AI log | Complete conversations in order showing step-by-step use, or ai-log/no-ai.txt. One-shot pasting costs points here and in the other criteria. | 5 |
| Video | About 5 minutes on one test, locators shown in the Elements panel, final run of all tests | 5 |
| Total |  | 40 |
