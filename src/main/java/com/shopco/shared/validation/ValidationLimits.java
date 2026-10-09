package com.shopco.shared.validation;

public final class ValidationLimits {

    private ValidationLimits() {
    }

    /*
     * =========================================================
     * COMMON
     * =========================================================
     */

    public static final int EMAIL_MAX = 254;

    public static final int PAGE_SIZE_MAX = 100;

    /*
     * =========================================================
     * AUTHENTICATION
     * =========================================================
     */

    public static final int PASSWORD_MIN = 12;

    public static final int PASSWORD_MAX = 72;

    /*
     * =========================================================
     * ORDERS / CHECKOUT
     * =========================================================
     */

    public static final int ORDER_NUMBER_MAX = 40;

    public static final int IDEMPOTENCY_KEY_MAX = 100;

    public static final int PROMOTION_CODE_MAX = 64;

    public static final int NAME_MAX = 100;

    public static final int PHONE_MAX = 30;

    public static final int ADDRESS_MAX = 255;

    public static final int CITY_MAX = 100;

    public static final int PROVINCE_MAX = 100;

    public static final int POSTAL_CODE_MAX = 20;

    public static final int COUNTRY_MAX = 100;

    /*
     * =========================================================
     * CART
     * =========================================================
     */

    public static final int CART_QUANTITY_MAX = 99;

    /*
     * =========================================================
     * PAYMENTS
     * =========================================================
     */

    public static final int PAYMENT_PROVIDER_MAX = 50;

    public static final int PAYMENT_EVENT_ID_MAX = 150;

    /*
     * =========================================================
     * CATALOG
     * =========================================================
     */

    public static final int PRODUCT_SEARCH_MAX = 100;

    public static final int PRODUCT_NAME_MAX = 200;

    public static final int PRODUCT_SLUG_MAX = 220;

    public static final int PRODUCT_DESCRIPTION_MAX = 10_000;

    public static final int PRODUCT_COLOUR_MAX = 80;

    public static final int PRODUCT_SIZE_MAX = 50;

    public static final int PRODUCT_SKU_MAX = 100;

    public static final int PRODUCT_IMAGE_URL_MAX = 1000;

    public static final int PRODUCT_IMAGE_ALT_TEXT_MAX = 255;

    public static final int CATEGORY_NAME_MAX = 100;

    public static final int CATEGORY_SLUG_MAX = 120;

    public static final int CATEGORY_DESCRIPTION_MAX = 500;

    /*
     * Prevent extremely large nested product requests.
     */
    public static final int PRODUCT_CATEGORY_IDS_MAX = 50;

    public static final int PRODUCT_VARIANTS_MAX = 200;

    public static final int PRODUCT_IMAGES_MAX = 50;

    /*
     * =========================================================
     * REVIEWS
     * =========================================================
     */

    public static final int REVIEW_TITLE_MAX = 150;

    public static final int REVIEW_BODY_MAX = 2000;

    /*
     * =========================================================
     * NEWSLETTER
     * =========================================================
     */

    public static final int NEWSLETTER_TOKEN_MAX = 512;
}