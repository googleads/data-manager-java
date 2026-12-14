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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.ads.datamanager.util.UserDataFormatter.Encoding;
import com.google.common.io.BaseEncoding;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.function.Function;
import org.junit.Test;

public class UserDataFormatterTest {
  private final UserDataFormatter formatter = UserDataFormatter.create();
  private final BaseEncoding hexEncoder = BaseEncoding.base16();

  @Test
  public void testFormatEmailAddress_validInputs() {
    assertEquals(
        "Case should be normalized in name",
        "quinny@example.com",
        formatter.formatEmailAddress("QuinnY@example.com"));
    assertEquals(
        "Case should be normalized in domain",
        "quinny@example.com",
        formatter.formatEmailAddress("QuinnY@EXAMPLE.com"));
    assertEquals(
        "Plus sign and everything after should not be stripped from non google emails",
        "user.name+nyc@example.com",
        formatter.formatEmailAddress("user.name+NYC@Example.com"));
  }

  @Test
  public void testFormatEmailAddress_invalidInput_throwsException() {
    assertThrows(
        "Null email address",
        IllegalArgumentException.class,
        () -> formatter.formatEmailAddress(null));
    assertThrows(
        "Email without user portion",
        IllegalArgumentException.class,
        () -> formatter.formatEmailAddress("@example.com"));
    assertThrows(
        "Email without domain",
        IllegalArgumentException.class,
        () -> formatter.formatEmailAddress("quinn"));
  }

  @Test
  public void testFormatEmailAddress_gmailVariations() {
    assertEquals(
        "jeffersonloveshiking@gmail.com",
        formatter.formatEmailAddress("jefferson.Loves.hiking@gmail.com"));
    assertEquals(
        "jeffersonloveshiking@gmail.com",
        formatter.formatEmailAddress("j.e.f..ferson.Loves.hiking@gmail.com"));
    assertEquals(
        "jeffersonloveshiking@googlemail.com",
        formatter.formatEmailAddress("jefferson.Loves.hiking@googlemail.com"));
    assertEquals(
        "jeffersonloveshiking@googlemail.com",
        formatter.formatEmailAddress("j.e.f..ferson.Loves.hiking@googlemail.com"));
    assertEquals(
        "Plus sign and everything after should be stripped from gmail.com address",
        "cloudysanfrancisco@gmail.com",
        formatter.formatEmailAddress("Cloudy.SanFrancisco+shopping@gmail.com"));
    assertEquals(
        "Plus sign and everything after should be stripped from googlemail.com address",
        "cloudysanfrancisco@googlemail.com",
        formatter.formatEmailAddress("Cloudy.SanFrancisco+shopping@googlemail.com"));
  }

  @Test
  public void testFormatPhoneNumber_validInputs() {
    String[][] validInputsOutputs = {
      {"1 800 555 0100", "+18005550100"},
      {"18005550100", "+18005550100"},
      {"+1 800-555-0100", "+18005550100"},
      {"441134960987", "+441134960987"},
      {"+441134960987", "+441134960987"},
      {"+44-113-496-0987", "+441134960987"},
    };
    for (String[] inputOutput : validInputsOutputs) {
      assertEquals(
          "Output incorrect for: " + inputOutput[0],
          inputOutput[1],
          formatter.formatPhoneNumber(inputOutput[0]));
    }
  }

  @Test
  public void testFormatPhoneNumber_invalidInput_throwsException() {
    assertThrows(
        "Null phone number",
        IllegalArgumentException.class,
        () -> formatter.formatPhoneNumber(null));
    assertThrows(
        "Non-digit phone number",
        IllegalArgumentException.class,
        () -> formatter.formatPhoneNumber("+abc-DEF"));
    assertThrows(
        "Phone number with only +",
        IllegalArgumentException.class,
        () -> formatter.formatPhoneNumber("++++"));
  }

  @Test
  public void testFormatGivenName_validInputs() {
    assertEquals("alex", formatter.formatGivenName(" Alex   "));
    assertEquals("Contains 'mr.' as a prefix", "alex", formatter.formatGivenName(" Mr. Alex   "));
    assertEquals("Contains 'mrs.' as a prefix", "alex", formatter.formatGivenName(" Mrs. Alex   "));
    assertEquals("Contains 'dr.' as a prefix", "alex", formatter.formatGivenName(" Dr. Alex   "));
    assertEquals("Contains 'dr.' as a suffix", "alex", formatter.formatGivenName(" Alex Dr."));
    assertEquals(
        "Contains 'mr' but not as a prefix", "mralex", formatter.formatGivenName(" Mralex   "));
  }

  @Test
  public void testFormatGivenName_invalidInput_throwsException() {
    assertThrows(
        "Null given name", IllegalArgumentException.class, () -> formatter.formatGivenName(null));
    assertThrows(
        "Empty name", IllegalArgumentException.class, () -> formatter.formatGivenName(" "));
    assertThrows(
        "Given name that only contains a prefix",
        IllegalArgumentException.class,
        () -> formatter.formatGivenName(" Mr. "));
  }

  @Test
  public void testFormatFamilyName_validInputs() {
    assertEquals("quinn", formatter.formatFamilyName(" Quinn   "));
    assertEquals("Hyphenated name", "quinn-alex", formatter.formatFamilyName("Quinn-Alex"));
    assertEquals(
        "Contains 'jr.' as a suffix with preceding comma",
        "quinn",
        formatter.formatFamilyName(" Quinn, Jr.   "));
    assertEquals(
        "Contains 'jr.' as a suffix with preceding comma",
        "quinn",
        formatter.formatFamilyName(" Quinn,Jr.   "));
    assertEquals("Contains 'sr.' as a suffix", "quinn", formatter.formatFamilyName(" Quinn Sr.  "));
    assertEquals(
        "Contains multiple suffixes", "quinn", formatter.formatFamilyName("quinn, jr. dds"));
    assertEquals(
        "Contains multiple suffixes", "quinn", formatter.formatFamilyName("quinn, jr., dds"));
    assertEquals(
        "Ends with suffix characters that aren't a suffix",
        "boardds",
        formatter.formatFamilyName("Boardds"));
    assertEquals(
        "Contains suffix character 'cpa' in the middle",
        "lacparm",
        formatter.formatFamilyName("lacparm"));
    assertEquals("quinn", formatter.formatFamilyName("Quinn III"));
    assertEquals("quinn", formatter.formatFamilyName("Quinn IV"));
    assertEquals("quinn", formatter.formatFamilyName("Quinn V"));
    assertEquals("quinnvi", formatter.formatFamilyName("Quinnvi"));
    assertEquals("quinn", formatter.formatFamilyName("Quinn jr. , sr."));
    assertEquals("quinn", formatter.formatFamilyName("Quinn jr.  , sr."));
    assertEquals("quinn", formatter.formatFamilyName("Quinn , jr."));
    assertEquals(
        "quinn",
        formatter.formatFamilyName(
            "Quinn, Jr., Sr., 2nd, 3rd, II, III, IV, V, VI, CPA, DC, DDS, VM, JD, MD, PhD"));
  }

  @Test
  public void testFormatFamilyName_largeStackedSuffixes_completesInLinearTime() {
    String stackedSuffixes = "x" + String.join("", Collections.nCopies(10000, " ii"));
    long startNanos = System.nanoTime();
    String formatted = formatter.formatFamilyName(stackedSuffixes);
    long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

    assertEquals("x", formatted);
    assertTrue("Expected < 2000 ms, took " + elapsedMs + " ms", elapsedMs < 2000);
  }

  @Test
  public void testFormatFamilyName_stackedSuffixesWithNonMatchingTail_doesNotBacktrack() {
    String adversarial = "x" + String.join("", Collections.nCopies(500, " jr.  ")) + "zzz";
    long startNanos = System.nanoTime();
    String formatted = formatter.formatFamilyName(adversarial);
    long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;

    assertEquals(adversarial, formatted);
    assertTrue("Expected < 2000 ms, took " + elapsedMs + " ms", elapsedMs < 2000);
  }

  @Test
  public void testFormatFamilyName_invalidInput_throwsException() {
    assertThrows(
        "Null given name", IllegalArgumentException.class, () -> formatter.formatFamilyName(null));
    assertThrows(
        "Empty name", IllegalArgumentException.class, () -> formatter.formatFamilyName(" "));
    assertThrows(
        "Family name that only contains a suffix",
        IllegalArgumentException.class,
        () -> formatter.formatFamilyName(", Jr. "));
    assertThrows(
        "Family name that only contains multiple suffixes",
        IllegalArgumentException.class,
        () -> formatter.formatFamilyName(",Jr.,DDS "));
  }

  @Test
  public void testFormatRegionCode_validInputs() {
    assertEquals("US", formatter.formatRegionCode("us"));
    assertEquals("US", formatter.formatRegionCode("us  "));
    assertEquals("US", formatter.formatRegionCode("  us  "));
  }

  @Test
  public void testFormatRegionCode_invalidInputs() {
    assertThrows(
        "Null region code", IllegalArgumentException.class, () -> formatter.formatRegionCode(null));
    assertThrows(
        "Empty region code", IllegalArgumentException.class, () -> formatter.formatRegionCode(""));
    assertThrows(
        "Blank region code",
        IllegalArgumentException.class,
        () -> formatter.formatRegionCode("  "));
    assertThrows(
        "Region code with < 2 chars",
        IllegalArgumentException.class,
        () -> formatter.formatRegionCode("u"));
    assertThrows(
        "Region code with > 2 chars",
        IllegalArgumentException.class,
        () -> formatter.formatRegionCode(" usa "));
    assertThrows(
        "Region code with intermediate spaces",
        IllegalArgumentException.class,
        () -> formatter.formatRegionCode(" u s "));
    assertThrows(
        "Region code with non-alpha chars",
        IllegalArgumentException.class,
        () -> formatter.formatRegionCode(" u2 "));
  }

  @Test
  public void testFormatPostalCode_validInputs() {
    assertEquals("94045", formatter.formatPostalCode("94045"));
    assertEquals("94045", formatter.formatPostalCode(" 94045  "));
    assertEquals("1229-076", formatter.formatPostalCode("1229-076"));
    assertEquals("1229-076", formatter.formatPostalCode("  1229-076  "));
  }

  @Test
  public void testFormatPostalCode_invalidInputs() {
    assertThrows(
        "Null postal code", IllegalArgumentException.class, () -> formatter.formatPostalCode(null));
    assertThrows(
        "Empty postal code", IllegalArgumentException.class, () -> formatter.formatPostalCode(""));
    assertThrows(
        "Blank postal code",
        IllegalArgumentException.class,
        () -> formatter.formatPostalCode("  "));
  }

  @Test
  public void testFormatAddressLine_validInputs() {
    assertEquals("1800 amphibious blvd", formatter.formatAddressLine(" 1800 Amphibious Blvd.  "));
  }

  @Test
  public void testFormatAddressLine_invalidInputs() {
    assertThrows(
        "Null address line",
        IllegalArgumentException.class,
        () -> formatter.formatAddressLine(null));
    assertThrows(
        "Empty address line",
        IllegalArgumentException.class,
        () -> formatter.formatAddressLine(""));
    assertThrows(
        "Blank address line",
        IllegalArgumentException.class,
        () -> formatter.formatAddressLine("   "));
  }

  @Test
  public void testFormatCity_validInputs() {
    assertEquals("mountain view", formatter.formatCity(" Mountain View  "));
    assertEquals("mountain view", formatter.formatCity("Mountain View,"));
  }

  @Test
  public void testFormatCity_invalidInputs() {
    assertThrows("Null city", IllegalArgumentException.class, () -> formatter.formatCity(null));
    assertThrows("Empty city", IllegalArgumentException.class, () -> formatter.formatCity(""));
    assertThrows("Blank city", IllegalArgumentException.class, () -> formatter.formatCity("   "));
  }

  @Test
  public void testFormatAdministrativeArea_validInputs() {
    assertEquals("ca", formatter.formatAdministrativeArea(" CA  "));
    assertEquals("california", formatter.formatAdministrativeArea(" California  "));
    assertEquals("ca", formatter.formatAdministrativeArea("CA,"));
  }

  @Test
  public void testFormatAdministrativeArea_invalidInputs() {
    assertThrows(
        "Null administrative area",
        IllegalArgumentException.class,
        () -> formatter.formatAdministrativeArea(null));
    assertThrows(
        "Empty administrative area",
        IllegalArgumentException.class,
        () -> formatter.formatAdministrativeArea(""));
    assertThrows(
        "Blank administrative area",
        IllegalArgumentException.class,
        () -> formatter.formatAdministrativeArea("   "));
  }

  @Test
  public void testHashString_validInputs() {
    Function<String, String> hashAndEncode = s -> hexEncoder.encode(formatter.hashString(s));
    assertEquals(
        "509E933019BB285A134A9334B8BB679DFF79D0CE023D529AF4BD744D47B4FD8A",
        hashAndEncode.apply("alexz@example.com"));
    assertEquals(
        "FB4F73A6EC5FDB7077D564CDD22C3554B43CE49168550C3B12C547B78C517B30",
        hashAndEncode.apply("+18005550100"));
    assertEquals(
        "FF75E73A0E768CC1FA28A64FAEBBCECCB562D7C05F2FFCDD8D100ABAD73E4579",
        hashAndEncode.apply("1800 amphibious blvd"));
  }

  @Test
  public void testHashString_invalidInput_throwsException() {
    assertThrows("Null string", IllegalArgumentException.class, () -> formatter.hashString(null));
    assertThrows("Empty string", IllegalArgumentException.class, () -> formatter.hashString(""));
    assertThrows("Blank string", IllegalArgumentException.class, () -> formatter.hashString(" "));
    assertThrows("Blank string", IllegalArgumentException.class, () -> formatter.hashString("  "));
  }

  @Test
  public void testHexEncode_validInputs() {
    assertEquals("61634B313233", formatter.hexEncode("acK123".getBytes(StandardCharsets.UTF_8)));
    assertEquals("3939395F58595A", formatter.hexEncode("999_XYZ".getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  public void testHexEncode_invalidInput_throwsException() {
    assertThrows(
        "Null byte array", IllegalArgumentException.class, () -> formatter.hexEncode(null));
    assertThrows(
        "Empty byte array", IllegalArgumentException.class, () -> formatter.hexEncode(new byte[0]));
  }

  @Test
  public void testBase64Encode_invalidInput_throwsException() {
    assertThrows(
        "Null byte array", IllegalArgumentException.class, () -> formatter.base64Encode(null));
    assertThrows(
        "Empty byte array",
        IllegalArgumentException.class,
        () -> formatter.base64Encode(new byte[0]));
  }

  @Test
  public void testBase64Encode_validInputs() {
    assertEquals("YWNLMTIz", formatter.base64Encode("acK123".getBytes(StandardCharsets.UTF_8)));
    assertEquals(
        "OTk5X1hZWg==", formatter.base64Encode("999_XYZ".getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  public void testProcessEmailAddress_validInputs_hexEncoding() {
    final String encodedHash = "509E933019BB285A134A9334B8BB679DFF79D0CE023D529AF4BD744D47B4FD8A";
    String[] variants = {
      "alexz@example.com",
      "  alexz@example.com",
      "  alexz@example.com",
      "  ALEXZ@example.com   ",
      "  alexz@EXAMPLE.com   ",
    };
    for (String emailVariant : variants) {
      assertEquals(encodedHash, formatter.processEmailAddress(emailVariant, Encoding.HEX));
    }
  }

  @Test
  public void testProcessEmailAddress_validInputs_base64Encoding() {
    final String encodedHash = "UJ6TMBm7KFoTSpM0uLtnnf950M4CPVKa9L10TUe0/Yo=";
    String[] variants = {
      "alexz@example.com",
      "  alexz@example.com",
      "  alexz@example.com",
      "  ALEXZ@example.com   ",
      "  alexz@EXAMPLE.com   ",
    };
    for (String emailVariant : variants) {
      assertEquals(encodedHash, formatter.processEmailAddress(emailVariant, Encoding.BASE64));
    }
  }

  @Test
  public void testProcessPhoneNumber_validInputs_hexEncoding() {
    final String encodedHash = "FB4F73A6EC5FDB7077D564CDD22C3554B43CE49168550C3B12C547B78C517B30";
    assertEquals(encodedHash, formatter.processPhoneNumber("+18005550100", Encoding.HEX));
    assertEquals(encodedHash, formatter.processPhoneNumber("   +1-800-555-0100", Encoding.HEX));
    assertEquals(encodedHash, formatter.processPhoneNumber("1-800-555-0100   ", Encoding.HEX));
  }

  @Test
  public void testProcessPhoneNumber_validInputs_base64Encoding() {
    final String encodedHash = "+09zpuxf23B31WTN0iw1VLQ85JFoVQw7EsVHt4xRezA=";
    assertEquals(encodedHash, formatter.processPhoneNumber("+18005550100", Encoding.BASE64));
    assertEquals(encodedHash, formatter.processPhoneNumber("   +1-800-555-0100", Encoding.BASE64));
    assertEquals(encodedHash, formatter.processPhoneNumber("1-800-555-0100   ", Encoding.BASE64));
  }

  @Test
  public void testProcessGivenName_validInputs_hexEncoding() {
    // Hex-encoded hash of "givenname".
    final String encodedHash = "128A07BFE2DF877C52076E60D7774CF5BAAA046C5A6C48DAF30FF43ECCA2F814";
    assertEquals(encodedHash, formatter.processFamilyName("Givenname", Encoding.HEX));
    assertEquals(encodedHash, formatter.processFamilyName("  GivenName  ", Encoding.HEX));
  }

  @Test
  public void testProcessGivenName_validInputs_base64Encoding() {
    // Base64-encoded hash of "givenname".
    final String encodedHash = "EooHv+Lfh3xSB25g13dM9bqqBGxabEja8w/0Psyi+BQ=";
    assertEquals(encodedHash, formatter.processFamilyName("Givenname", Encoding.BASE64));
    assertEquals(encodedHash, formatter.processFamilyName("  GivenName  ", Encoding.BASE64));
  }

  @Test
  public void testProcessFamilyName_validInputs_hexEncoding() {
    // Hex-encoded hash of "familyname".
    final String encodedHash = "77762C287E61CE065BEE5C15464012C6FBE088398B8057627D5577249430D574";
    assertEquals(encodedHash, formatter.processFamilyName("Familyname", Encoding.HEX));
    assertEquals(encodedHash, formatter.processFamilyName("  FamilyName ", Encoding.HEX));
  }

  @Test
  public void testProcessFamilyName_validInputs_base64Encoding() {
    // Base64-encoded hash of "familyname".
    final String encodedHash = "d3YsKH5hzgZb7lwVRkASxvvgiDmLgFdifVV3JJQw1XQ=";
    assertEquals(encodedHash, formatter.processFamilyName("Familyname", Encoding.BASE64));
    assertEquals(encodedHash, formatter.processFamilyName("  FamilyName ", Encoding.BASE64));
  }

  @Test
  public void testProcessRegionCode_validInputs() {
    assertEquals("US", formatter.formatRegionCode(" us"));
    assertEquals("US", formatter.formatRegionCode(" uS "));
  }

  @Test
  public void testProcessPostalCode_validInputs() {
    assertEquals("1229-076", formatter.formatPostalCode("1229-076"));
    assertEquals("1229-076", formatter.formatPostalCode(" 1229-076  "));
  }

  @Test
  public void testProcessAddressLine_validInputs_hexEncoding() {
    final String encodedHash = "FF75E73A0E768CC1FA28A64FAEBBCECCB562D7C05F2FFCDD8D100ABAD73E4579";
    assertEquals(
        encodedHash, formatter.processAddressLine(" 1800 Amphibious Blvd.  ", Encoding.HEX));
  }

  @Test
  public void testProcessAddressLine_validInputs_base64Encoding() {
    final String encodedHash = "/3XnOg52jMH6KKZPrrvOzLVi18BfL/zdjRAKutc+RXk=";
    assertEquals(
        encodedHash, formatter.processAddressLine(" 1800 Amphibious Blvd.  ", Encoding.BASE64));
  }

  @Test
  public void testProcessCity_validInputs() {
    assertEquals("mountain view", formatter.processCity(" Mountain View  "));
  }

  @Test
  public void testProcessAdministrativeArea_validInputs() {
    assertEquals("ca", formatter.processAdministrativeArea(" CA  "));
  }
}
