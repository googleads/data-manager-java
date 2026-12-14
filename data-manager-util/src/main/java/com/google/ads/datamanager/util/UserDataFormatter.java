// Copyright 2025 Google LLC
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

package com.google.ads.datamanager.util;

import com.google.common.base.Preconditions;
import com.google.common.io.BaseEncoding;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * Utility for normalizing and formatting user data.
 *
 * <p>Methods fall into two categories:
 *
 * <ol>
 *   <li><em>Convenience methods</em> named {@code process...(...)} that handle <em>all</em>
 *       formatting, hashing and encoding of a specific type of data in one method call. Each of
 *       these methods is overloaded with a signature that also accepts an {@link Encrypter}
 *       instance that encrypts the data after formatting and hashing.
 *   <li><em>Fine-grained methods</em> such as {@code format...(...)}, encoding, and hashing methods
 *       that perform a specific data processing step.
 * </ol>
 *
 * <p>Using the convenience methods is easier, less error-prone, and more concise. For example,
 * compare the two approaches to format, hash, and encode an email address:
 *
 * <pre>
 *   // Uses a convenience method.
 *   String result1 = formatter.processEmailAddress(emailAddress, Encoding.HEX);
 *
 *   // Uses a chain of fine-grained method calls.
 *   String result = formatter.hexEncode(formatter.hashString(formatter.formatEmailAddress(emailAddress)))
 * </pre>
 *
 * <p>Methods throw {@link IllegalArgumentException} when passed invalid input. Since arguments to
 * these methods contain user data, exception messages <em>don't</em> include the argument values.
 *
 * <p>Instances of this class are <em>not</em> thread-safe.
 */
@NotThreadSafe
public class UserDataFormatter {

  /** SHA-256 digest. Instances of MessageDigest are not thread safe. */
  private final MessageDigest sha256Digest;

  /** Encoder for hex. */
  private final BaseEncoding hexEncoder = BaseEncoding.base16();

  /** Encoder for Base64. */
  private final BaseEncoding base64Encoder = BaseEncoding.base64();

  /** Locale for case conversions. Uses the root locale for consistency. */
  private static final Locale LOCALE = Locale.ROOT;

  /** Pattern that matches any whitespace character. */
  private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s");

  /** Pattern that matches the period (.) character. */
  private static final Pattern PERIOD_PATTERN = Pattern.compile("\\.");

  /** Pattern that matches all non-digits. */
  private static final Pattern NON_DIGIT_PATTERN = Pattern.compile("\\D");

  /** Pattern that matches all prefixes for a given name. */
  private static final Pattern GIVEN_NAME_PREFIX_PATTERN =
      Pattern.compile("(?:mr|mrs|ms|dr)\\.(?:\\s|$)");

  /** Family name suffixes ordered by descending length so longer matches take precedence. */
  private static final String[] FAMILY_NAME_SUFFIXES = {
    "iii", "jr.", "sr.", "2nd", "3rd", "cpa", "dds", "phd", "ii", "iv", "vi", "dc", "vm", "jd",
    "md", "v",
  };

  /** Pattern that matches all uppercase characters. */
  private static final Pattern ALL_UPPERCASE_CHARS_PATTERN = Pattern.compile("^[A-Z]+$");

  /** Pattern that matches all non-alphanumeric characters, except spaces. */
  private static final Pattern SYMBOL_PATTERN = Pattern.compile("[^\\p{L}\\p{N}\\s]");

  private UserDataFormatter(MessageDigest sha256Digest) {
    this.sha256Digest = sha256Digest;
  }

  public enum Encoding {
    HEX,
    BASE64;
  }

  /** Returns a new instance. */
  public static UserDataFormatter create() {
    MessageDigest sha256Digest;
    try {
      sha256Digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException("Failed to obtain a SHA-256 message digest", e);
    }
    return new UserDataFormatter(sha256Digest);
  }

  /**
   * Returns the provided email address, normalized and formatted.
   *
   * @param emailAddress the email address to format
   * @throws IllegalArgumentException if {@code emailAddress} is invalid. Examples of an invalid
   *     value include a {@code null}, blank, or empty string, an email address without a domain, or
   *     an email address that contains spaces.
   */
  public String formatEmailAddress(String emailAddress) {
    // Checks for null using checkArgument instead of checkNotNull so the caller only needs to
    // handle IllegalArgumentException.
    Preconditions.checkArgument(emailAddress != null, "Null email address");
    // Removes leading and trailing whitespace.
    emailAddress = emailAddress.trim();
    Preconditions.checkArgument(!emailAddress.isEmpty(), "Empty or blank email address");
    Preconditions.checkArgument(
        !WHITESPACE_PATTERN.matcher(emailAddress).matches(),
        "Email contains intermediate whitespace");
    String[] emailParts =
        emailAddress
            // Converts to lowercase.
            .toLowerCase(LOCALE)
            // Splits into the username and domain components of the email address.
            .split("@", 2);
    Preconditions.checkArgument(emailParts.length == 2, "Email is not of the form user@domain");
    String username = emailParts[0];
    String domain = emailParts[1];
    Preconditions.checkArgument(!username.isEmpty(), "Email address without the domain is empty");
    Preconditions.checkArgument(!domain.isEmpty(), "Domain of email address is empty");

    if ("gmail.com".equals(domain) || "googlemail.com".equals(domain)) {
      // Handles variations of Gmail addresses. See:
      // https://gmail.googleblog.com/2008/03/2-hidden-ways-to-get-more-from-your.html
      // "Create variations of your email address" at:
      // https://support.google.com/a/users/answer/9282734

      // Removes plus sign (+) and all characters that follow it.
      int plusIndex = username.indexOf('+');
      if (plusIndex != -1) {
        username = username.substring(0, plusIndex);
      }

      // Removes all periods (.).
      username = PERIOD_PATTERN.matcher(username).replaceAll("");
    }

    // Throws an exception if any of the above results in no characters in the username.
    Preconditions.checkArgument(
        !username.isEmpty(), "Email address without the domain name is empty after normalization");

    return String.format("%s@%s", username, domain);
  }

  /**
   * Returns the provided phone number, normalized and formatted.
   *
   * @param phoneNumber the phone number to format
   * @throws IllegalArgumentException if {@code phoneNumber} is invalid. Examples of an invalid
   *     value include a {@code null}, blank, or empty string, or a phone number that contains no
   *     digits.
   */
  public String formatPhoneNumber(String phoneNumber) {
    // Checks for null using checkArgument instead of checkNotNull so the caller only needs to
    // handle IllegalArgumentException.
    Preconditions.checkArgument(phoneNumber != null, "Null phone number");
    phoneNumber = phoneNumber.trim();
    Preconditions.checkArgument(!phoneNumber.isEmpty(), "Empty or blank phone number");

    // Removes all non-digits.
    String digitsOnly = NON_DIGIT_PATTERN.matcher(phoneNumber).replaceAll("");

    // Returns null if no digits were in the phoneNumber.
    Preconditions.checkArgument(!digitsOnly.isEmpty(), "Phone number contains no digits");

    // Prepends a '+' symbol.
    return String.format("+%s", digitsOnly);
  }

  /**
   * Returns the provided given name, normalized and formatted.
   *
   * @param givenName the given name to format
   * @throws IllegalArgumentException if {@code givenName} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string, or a name that consists only of a prefix
   *     such as "Mrs.".
   */
  public String formatGivenName(String givenName) {
    Preconditions.checkArgument(givenName != null, "Null given name");
    givenName = givenName.trim();
    Preconditions.checkArgument(!givenName.isEmpty(), "Empty or blank given name");
    givenName = givenName.toLowerCase(LOCALE);
    String withoutPrefix = GIVEN_NAME_PREFIX_PATTERN.matcher(givenName).replaceAll("").trim();
    Preconditions.checkArgument(!withoutPrefix.isEmpty(), "Given name consists solely of a prefix");
    return withoutPrefix;
  }

  /**
   * Returns the provided family name, normalized and formatted.
   *
   * @param familyName the family name to format
   * @throws IllegalArgumentException if {@code familyName} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string, or a name that consists only of a suffix
   *     such as "Jr.".
   */
  public String formatFamilyName(String familyName) {
    Preconditions.checkArgument(familyName != null, "Null family name");
    familyName = familyName.trim();
    Preconditions.checkArgument(!familyName.isEmpty(), "Empty or blank family name");
    familyName = familyName.toLowerCase(LOCALE);

    familyName = stripTrailingFamilyNameSuffixes(familyName);
    Preconditions.checkArgument(!familyName.isEmpty(), "Family name consists solely of a suffix");
    return familyName;
  }

  /**
   * Strips all trailing family name suffixes in a single linear backward pass to avoid quadratic
   * regex scans and backtracking.
   */
  private static String stripTrailingFamilyNameSuffixes(String familyName) {
    Matcher whitespaceMatcher = WHITESPACE_PATTERN.matcher(familyName);
    int end = familyName.length();
    while (end > 0) {
      int suffixEnd = end;
      while (suffixEnd > 0 && whitespaceMatcher.region(suffixEnd - 1, suffixEnd).matches()) {
        suffixEnd--;
      }
      String matchedSuffix = null;
      for (String suffix : FAMILY_NAME_SUFFIXES) {
        int start = suffixEnd - suffix.length();
        if (start >= 0 && familyName.regionMatches(start, suffix, 0, suffix.length())) {
          matchedSuffix = suffix;
          break;
        }
      }
      if (matchedSuffix == null) {
        break;
      }

      int suffixStart = suffixEnd - matchedSuffix.length();
      int sepStart = suffixStart;
      while (sepStart > 0 && whitespaceMatcher.region(sepStart - 1, sepStart).matches()) {
        sepStart--;
      }

      if (sepStart > 0 && familyName.charAt(sepStart - 1) == ',') {
        end = sepStart - 1;
      } else if (sepStart < suffixStart) {
        end = sepStart;
      } else {
        break;
      }
    }
    return familyName.substring(0, end).trim();
  }

  /**
   * Returns the provided region code, normalized and formatted.
   *
   * @param regionCode the region code to format
   * @throws IllegalArgumentException if {@code regionCode} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string, or a code that's not exactly 2 characters,
   *     or a code with non-alpha characters.
   */
  public String formatRegionCode(String regionCode) {
    Preconditions.checkArgument(regionCode != null, "Null region code");
    regionCode = regionCode.trim().toUpperCase(LOCALE);
    Preconditions.checkArgument(!regionCode.isEmpty(), "Empty or blank region code");
    // Verifies it's a 2-character code since the API requires an ISO 3166-1 alpha-2 code
    // (https://en.wikipedia.org/wiki/ISO_3166-1_alpha-2).
    Preconditions.checkArgument(
        regionCode.length() == 2,
        "Region code length is %s, but length must be 2",
        regionCode.length());
    Preconditions.checkArgument(
        ALL_UPPERCASE_CHARS_PATTERN.matcher(regionCode).matches(),
        "Region code contains characters other than A-Z");
    return regionCode;
  }

  /**
   * Returns the provided postal code, normalized and formatted.
   *
   * @param postalCode the postal code to format
   * @throws IllegalArgumentException if {@code postalCode} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string.
   */
  public String formatPostalCode(String postalCode) {
    Preconditions.checkArgument(postalCode != null, "Null postal code");
    postalCode = postalCode.trim();
    Preconditions.checkArgument(!postalCode.isEmpty(), "Empty or blank postal code");
    return postalCode;
  }

  /**
   * Returns the normalized and formatted location string.
   *
   * @param value the string to format
   * @param label the label used for error messages
   * @throws IllegalArgumentException if {@code value} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string.
   */
  private String formatLocationString(String value, String label) {
    Preconditions.checkArgument(value != null, "Null %s", label);
    value = value.trim().toLowerCase(LOCALE);
    value = SYMBOL_PATTERN.matcher(value).replaceAll("");
    Preconditions.checkArgument(!value.isEmpty(), "Empty or blank %s", label);
    return value;
  }

  /**
   * Returns the provided address line, normalized and formatted.
   *
   * @param addressLine the address line to format
   * @throws IllegalArgumentException if {@code addressLine} is invalid. Examples of an invalid
   *     value include a {@code null}, blank, or empty string.
   */
  public String formatAddressLine(String addressLine) {
    return formatLocationString(addressLine, "address line");
  }

  /**
   * Returns the provided city, normalized and formatted.
   *
   * @param city the city to format
   * @throws IllegalArgumentException if {@code city} is invalid. Examples of an invalid value
   *     include a {@code null}, blank, or empty string.
   */
  public String formatCity(String city) {
    return formatLocationString(city, "city");
  }

  /**
   * Returns the provided administrative area, normalized and formatted.
   *
   * @param administrativeArea the administrative area to format
   * @throws IllegalArgumentException if {@code administrativeArea} is invalid. Examples of an
   *     invalid value include a {@code null}, blank, or empty string.
   */
  public String formatAdministrativeArea(String administrativeArea) {
    return formatLocationString(administrativeArea, "administrative area");
  }

  /**
   * Returns the SHA-256 hash of the provided string.
   *
   * @param s the string to hash
   * @throws IllegalArgumentException if the string is null, blank, or empty
   */
  public byte[] hashString(String s) {
    Preconditions.checkArgument(s != null, "Null string");
    // Rejects an empty or blank string. The digest() method accepts a byte array based on an empty
    // or blank string, but it's extremely unlikely that an empty string is valid in the context of
    // formatting user data.
    Preconditions.checkArgument(!s.trim().isEmpty(), "Empty or blank string");
    return sha256Digest.digest(s.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Returns the provided byte array, encoded using hex (base 16) encoding.
   *
   * @param bytes the byte array to encode
   * @throws IllegalArgumentException if the byte array is null or empty
   */
  public String hexEncode(byte[] bytes) {
    Preconditions.checkArgument(bytes != null, "Null byte array");
    Preconditions.checkArgument(bytes.length > 0, "Empty byte array");
    return hexEncoder.encode(bytes);
  }

  /**
   * Returns the provided byte array, encoded using Base64 encoding.
   *
   * @param bytes the byte array to encode
   * @throws IllegalArgumentException if the byte array is null or empty
   */
  public String base64Encode(byte[] bytes) {
    Preconditions.checkArgument(bytes != null, "Null byte array");
    Preconditions.checkArgument(bytes.length > 0, "Empty byte array");
    return base64Encoder.encode(bytes);
  }

  /**
   * Formats the email address, hashes, and encodes using the specified encoding.
   *
   * <p>This is a convenience method that combines {@link #formatEmailAddress(String)}, {@link
   * #hashString(String)}, and either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])}
   * into a single call.
   *
   * @return the email address, formatted, hashed, and encoded for the {@code
   *     UserIdentifier.email_address} field in the API.
   * @throws IllegalArgumentException if the email address is invalid
   */
  public String processEmailAddress(String email, Encoding encoding) {
    return hashAndEncode(formatEmailAddress(email), encoding);
  }

  /**
   * Formats the email address, hashes, base 64-encodes, encrypts, and encodes using the specified
   * encoding.
   *
   * <p>This is a convenience method that combines {@link #formatEmailAddress(String)}, {@link
   * #hashString(String)}, {@link #base64Encode(byte[])}, {@link Encrypter#encrypt(String)}, and
   * either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])} into a single call.
   *
   * @return the email address, formatted, hashed, encrypted, and encoded for the {@code
   *     UserIdentifier.email_address} field in the API.
   * @throws IllegalArgumentException if the email address is invalid
   * @throws NullPointerException if {@code encrypter} is null
   */
  public String processEmailAddress(String email, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    return hashEncodeAndEncrypt(formatEmailAddress(email), encoding, encrypter);
  }

  /**
   * Formats the phone number, hashes, and encodes using the specified encoding.
   *
   * <p>This is a convenience method that combines {@link #formatPhoneNumber(String)}, {@link
   * #hashString(String)}, and either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])}
   * into a single call.
   *
   * @return the phone number, formatted, hashed, and encoded for the {@code
   *     UserIdentifier.phone_number} field in the API.
   * @throws IllegalArgumentException if the phone number is invalid
   */
  public String processPhoneNumber(String phoneNumber, Encoding encoding) {
    return hashAndEncode(formatPhoneNumber(phoneNumber), encoding);
  }

  /**
   * Formats the phone number, hashes, base 64-encodes, encrypts, and encodes using the specified
   * encoding.
   *
   * <p>This is a convenience method that combines {@link #formatPhoneNumber(String)}, {@link
   * #hashString(String)}, {@link #base64Encode(byte[])}, {@link Encrypter#encrypt(String)}, and
   * either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])} into a single call.
   *
   * @return the phone number, formatted, hashed, encrypted, and encoded for the {@code
   *     UserIdentifier.phone_number} field in the API.
   * @throws IllegalArgumentException if the phone number is invalid
   * @throws NullPointerException if {@code encrypter} is null
   */
  public String processPhoneNumber(String phoneNumber, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    return hashEncodeAndEncrypt(formatPhoneNumber(phoneNumber), encoding, encrypter);
  }

  /**
   * Formats the given name, hashes, and encodes using the specified encoding.
   *
   * <p>This is a convenience method that combines {@link #formatGivenName(String)}, {@link
   * #hashString(String)}, and either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])}
   * into a single call.
   *
   * @throws IllegalArgumentException if the given name is invalid
   * @return the given name, formatted, hashed, and encoded for the {@code AddressInfo.given_name}
   *     field in the API.
   */
  public String processGivenName(String givenName, Encoding encoding) {
    return hashAndEncode(formatGivenName(givenName), encoding);
  }

  /**
   * Formats the given name, hashes, base 64-encodes, encrypts, and encodes using the specified
   * encoding.
   *
   * <p>This is a convenience method that combines {@link #formatGivenName(String)}, {@link
   * #hashString(String)}, {@link #base64Encode(byte[])}, {@link Encrypter#encrypt(String)}, and
   * either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])} into a single call.
   *
   * @return the given name, formatted, hashed, encrypted, and encoded for the {@code
   *     AddressInfo.given_name} field in the API.
   * @throws IllegalArgumentException if the given name is invalid
   * @throws NullPointerException if {@code encrypter} is null
   */
  public String processGivenName(String givenName, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    return hashEncodeAndEncrypt(formatGivenName(givenName), encoding, encrypter);
  }

  /**
   * Formats the family name, hashes, and encodes using the specified encoding.
   *
   * <p>This is a convenience method that combines {@link #formatFamilyName(String)}, {@link
   * #hashString(String)}, and either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])}
   * into a single call.
   *
   * @throws IllegalArgumentException if the family name is invalid
   * @return the family name, formatted, hashed, and encoded for the {@code AddressInfo.family_name}
   *     field in the API.
   */
  public String processFamilyName(String givenName, Encoding encoding) {
    return hashAndEncode(formatFamilyName(givenName), encoding);
  }

  /**
   * Formats the family name, hashes, base 64-encodes, encrypts, and encodes using the specified
   * encoding.
   *
   * <p>This is a convenience method that combines {@link #formatFamilyName(String)}, {@link
   * #hashString(String)}, {@link #base64Encode(byte[])}, {@link Encrypter#encrypt(String)}, and
   * either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])} into a single call.
   *
   * @return the family name, formatted, hashed, encrypted, and encoded for the {@code
   *     AddressInfo.family_name} field in the API.
   * @throws IllegalArgumentException if the family name is invalid
   * @throws NullPointerException if {@code encrypter} is null
   */
  public String processFamilyName(String givenName, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    return hashEncodeAndEncrypt(formatFamilyName(givenName), encoding, encrypter);
  }

  /**
   * Processes the region code.
   *
   * <p>This is a convenience method that simply calls {@link #formatRegionCode(String)}. This
   * method exists for consistency so that all data types have a {@code process...} method.
   *
   * <p>Doesn't require an {@link Encoding} since region codes shouldn't be encoded or hashed.
   *
   * <p>There is no overloaded counterpart that takes an {@link Encrypter} since region codes
   * shouldn't be encrypted.
   *
   * @return the region code, formatted for the {@code AddressInfo.region_code} field in the API.
   * @throws IllegalArgumentException if the region code is invalid
   */
  public String processRegionCode(String regionCode) {
    return formatRegionCode(regionCode);
  }

  /**
   * Processes the postal code.
   *
   * <p>This is a convenience method that simply calls {@link #formatPostalCode(String)}. This
   * method exists for consistency so that all data types have a {@code process...} method.
   *
   * <p>Doesn't require an {@link Encoding} since postal codes shouldn't be encoded or hashed.
   *
   * <p>There is no overloaded counterpart that takes an {@link Encrypter} since postal codes
   * shouldn't be encrypted.
   *
   * @return the region code, formatted for the {@code AddressInfo.postal_code} field in the API.
   * @throws IllegalArgumentException if the postal code is invalid
   */
  public String processPostalCode(String postalCode) {
    return formatPostalCode(postalCode);
  }

  /**
   * Formats the address line, hashes, and encodes using the specified encoding.
   *
   * <p>This is a convenience method that combines {@link #formatAddressLine(String)}, {@link
   * #hashString(String)}, and either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])}
   * into a single call.
   *
   * @return the address line, formatted, hashed, and encoded for the {@code
   *     AddressInfo.address_line} field in the API.
   * @throws IllegalArgumentException if the address line is invalid
   */
  public String processAddressLine(String addressLine, Encoding encoding) {
    return hashAndEncode(formatAddressLine(addressLine), encoding);
  }

  /**
   * Formats the address line, hashes, base 64-encodes, encrypts, and encodes using the specified
   * encoding.
   *
   * <p>This is a convenience method that combines {@link #formatAddressLine(String)}, {@link
   * #hashString(String)}, {@link #base64Encode(byte[])}, {@link Encrypter#encrypt(String)}, and
   * either {@link #hexEncode(byte[])} or {@link #base64Encode(byte[])} into a single call.
   *
   * @return the address line, formatted, hashed, encrypted, and encoded for the {@code
   *     AddressInfo.address_line} field in the API.
   * @throws IllegalArgumentException if the address line is invalid
   * @throws NullPointerException if {@code encrypter} is null
   */
  public String processAddressLine(String addressLine, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    return hashEncodeAndEncrypt(formatAddressLine(addressLine), encoding, encrypter);
  }

  /**
   * Processes the city.
   *
   * <p>This is a convenience method that simply calls {@link #formatCity(String)}. This method
   * exists for consistency so that all data types have a {@code process...} method.
   *
   * <p>Doesn't require an {@link Encoding} since cities shouldn't be encoded or hashed.
   *
   * <p>There is no overloaded counterpart that takes an {@link Encrypter} since cities shouldn't be
   * encrypted.
   *
   * @return the city, formatted for the {@code AddressInfo.city} field in the API.
   * @throws IllegalArgumentException if the city is invalid
   */
  public String processCity(String city) {
    return formatCity(city);
  }

  /**
   * Processes the administrative area.
   *
   * <p>This is a convenience method that simply calls {@link #formatAdministrativeArea(String)}.
   * This method exists for consistency so that all data types have a {@code process...} method.
   *
   * <p>Doesn't require an {@link Encoding} since administrative areas shouldn't be encoded or
   * hashed.
   *
   * <p>There is no overloaded counterpart that takes an {@link Encrypter} since administrative
   * areas shouldn't be encrypted.
   *
   * @return the administrative area, formatted for the {@code AddressInfo.administrative_area}
   *     field in the API.
   * @throws IllegalArgumentException if the administrative area is invalid
   */
  public String processAdministrativeArea(String administrativeArea) {
    return formatAdministrativeArea(administrativeArea);
  }

  /**
   * Hashes the string and then encodes using the specified encoding.
   *
   * @param normalizedString a string that has already been normalized
   * @param encoding the encoding to use
   */
  private String hashAndEncode(String normalizedString, Encoding encoding) {
    byte[] hashBytes = hashString(normalizedString);
    return encode(hashBytes, encoding);
  }

  /**
   * Hashes the string, encodes for encryption, encrypts, and then encodes using the specified
   * encoding.
   *
   * @param normalizedString a string that has already been normalized
   * @param encoding the encoding to use
   * @param encrypter the Encrypter to use
   */
  private String hashEncodeAndEncrypt(
      String normalizedString, Encoding encoding, Encrypter encrypter) {
    Preconditions.checkNotNull(encrypter, "Null encrypter");
    // Hashes the string and encodes using Base64, as required by the Data Manager API.
    String hashBase64 = hashAndEncode(normalizedString, Encoding.BASE64);
    // Encrypts the base64-encoded hash.
    byte[] encryptedHashHex = encrypter.encrypt(hashBase64);
    // Encodes the encryption output using the specified encoding.
    return encode(encryptedHashHex, encoding);
  }

  /**
   * Returns the bytes encoded using the specified encoding.
   *
   * @throws IllegalArgumentException if the bytes are null or empty, or if the encoding is not
   *     recognized
   */
  private String encode(byte[] bytes, Encoding encoding) {
    switch (encoding) {
      case HEX:
        return hexEncode(bytes);
      case BASE64:
        return base64Encode(bytes);
      default:
        throw new IllegalArgumentException("Invalid encoding: " + encoding);
    }
  }
}
