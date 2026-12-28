package de.schliweb.makeacopy.address;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * First AlamatScan address-processing pipeline.
 *
 * Raw OCR is never changed. This class creates a separate, editable suggestion from OCR text.
 * V1 deliberately prefers an unresolved value over an unsupported correction.
 */
public final class AlamatScanProcessor {
  private static final String TAG = "AlamatScan";
  private static final Pattern PHONE =
      Pattern.compile("(?<![A-Za-z0-9])(?:\\+?62|0)?[\\s(.-]*[0-9OIl|gqSBZs]{7,}(?:[\\s)./-]*[0-9OIl|gqSBZs]{2,}(?![A-Za-z0-9])");
  private static final Pattern POSTAL = Pattern.compile("(?<!\\d)\\d{5}(?!\\d)");
  private static final Pattern ROLE = Pattern.compile("(?i)^\\s*(PENERIMA|PENGIRIM)\\s*[:\\-]?\\s*(.*)$");

  private AlamatScanProcessor() {}

  public static Result process(Context context, String rawText) {
    String raw = rawText == null ? "" : rawText;
    String[] lines = raw.split("\\R");
    String[] clean = lines.clone();

    PhoneMatch phone = findPhone(lines);
    String name = "";
    String role = "";
    if (phone != null) {
      int anchor = phone.lineIndex;
      // The name may be on the same line as the phone, on either side of it.
      String sameLine = clean[anchor];
      Matcher roleMatcher = ROLE.matcher(sameLine);
      if (roleMatcher.find()) {
        role = roleMatcher.group(1).toUpperCase(Locale.ROOT);
        sameLine = roleMatcher.group(2);
      }
      sameLine = stripContactLabels(removePhoneCandidate(sameLine, phone.raw));
      if (!sameLine.isEmpty() && !containsPhoneLikeSequence(sameLine)
          && sameLine.split("\\s+").length <= 6) {
        name = sameLine;
      }
      if (name.isEmpty()) {
        // The specification says a name is adjacent to its number with no intervening words.
        // Without OCR boxes, V1 only examines the immediately neighboring text line.
        for (int candidate : new int[] {anchor - 1, anchor + 1}) {
          if (candidate < 0 || candidate >= clean.length) continue;
          String value = clean[candidate].trim();
          Matcher roleLine = ROLE.matcher(value);
          if (roleLine.find()) {
            role = roleLine.group(1).toUpperCase(Locale.ROOT);
            value = roleLine.group(2).trim();
          }
          if (!value.isEmpty() && !containsPhoneLikeSequence(value) && !looksLikeAddressLine(value)
              && value.split("\\s+").length <= 6) {
            name = value;
            break;
          }
        }
      }
    }

    String contact = phone == null ? "" : phone.normalized;
    String province = "";
    String regency = "";
    String district = "";
    List<String> secondary = new ArrayList<>();
    String reviewNote = "";
    try (WilayahDatabase db = new WilayahDatabase(context)) {
      AddressMatch match = db.match(raw);
      province = match.province;
      regency = match.regency;
      district = match.district;

      String postalCode = findPostalCode(raw);
      if (!postalCode.isEmpty()) {
        AddressMatch byPostal = db.matchPostalCode(postalCode);
        if (byPostal == null) {
          reviewNote = "Postal code has multiple Kecamatan candidates; please review.";
        } else if (district.isEmpty()) {
          province = firstNonEmpty(province, byPostal.province);
          regency = firstNonEmpty(regency, byPostal.regency);
          district = byPostal.district;
        } else if (!district.equals(byPostal.district)) {
          reviewNote = "Kecamatan name and postal code disagree; please review.";
        }
      }
    } catch (Exception e) {
      reviewNote = "Offline wilayah database unavailable; administrative matching needs review.";
      Log.w(TAG, reviewNote, e);
    }
    if (reviewNote.isEmpty()) {
      reviewNote = district.isEmpty()
          ? "Kecamatan not identified; please review the address."
          : "Kecamatan candidate identified; verify before copying.";
    }

    for (int i = 0; i < lines.length; i++) {
      String line = lines[i].trim();
      if (line.isEmpty()) continue;
      if (phone != null && i == phone.lineIndex) line = removePhoneCandidate(line, phone.raw);
      if (!name.isEmpty() && line.equalsIgnoreCase(name)) continue;
      Matcher roleMatcher = ROLE.matcher(line);
      if (roleMatcher.find()) line = roleMatcher.group(2).trim();
      String normalizedLine = normalize(line);
      boolean administrativeOnly =
          (!province.isEmpty() && normalizedLine.equals(normalize(province)))
              || (!regency.isEmpty() && normalizedLine.equals(normalize(regency)))
              || (!district.isEmpty() && normalizedLine.equals(normalize(district)));
      if (administrativeOnly) continue;
      // Strip the administrative hierarchy only from a slash-delimited hierarchy line.
      // Do not remove a district-name substring from a village such as "Balapulang Wetan".
      if (line.contains("/") && ((!province.isEmpty() && containsIgnoreCase(line, province))
          || (!regency.isEmpty() && containsIgnoreCase(line, regency)))) {
        line = removeRegionComponents(line, province, regency, district);
      }
      if (line.isEmpty()) continue;
      // Keep all remaining address details; do not discard a line merely because it is uncertain.
      if (!line.equalsIgnoreCase(name)) secondary.add(line);
    }
    String secondAddress = String.join(" ", secondary).replaceAll("\\s+", " ").trim();
    String mainAddress = joinNonEmpty(province, regency, district);
    String normalized = String.join("\n", name, contact, mainAddress, secondAddress);
    return new Result(raw, name, contact, mainAddress, secondAddress, role, normalized, reviewNote);
  }

  private static PhoneMatch findPhone(String[] lines) {
    for (int i = 0; i < lines.length; i++) {
      Matcher m = PHONE.matcher(lines[i]);
      while (m.find()) {
        String raw = m.group().trim();
        String digits = raw.replaceAll("[\\s()./-]", "")
            .replace('O','0').replace('o','0').replace('I','1').replace('l','1')
            .replace('|','1').replace('g','9').replace('q','9').replace('S','5')
            .replace('s','5').replace('B','8').replace('Z','2')
            .replaceAll("[^0-9]", "");
        boolean explicitContactLabel =
            lines[i].matches("(?is).*\\b(?:no\\.?\\s*hp|hp|handphone|wa|whatsapp|telp|telepon|contact)\\b.*");
        // Mobile prefixes are strong evidence. Landline-like 02x/03x numbers require a label.
        if (!digits.startsWith("08") && !digits.startsWith("62") && !explicitContactLabel) continue;
        String normalized = normalizeIndonesianPhone(digits);
        if (!normalized.isEmpty()) return new PhoneMatch(i, raw, normalized);
      }
    }
    return null;
  }

  private static String normalizeIndonesianPhone(String digits) {
    if (digits == null || digits.isEmpty()) return "";
    String national;
    if (digits.startsWith("0")) national = digits.substring(1);
    else if (digits.startsWith("62")) national = digits.substring(2);
    else return ""; // Do not infer a country code for an unprefixed number.
    if (national.length() < 8 || national.length() > 13) return "";
    if (!national.startsWith("8") && !national.startsWith("2") && !national.startsWith("3")
        && !national.startsWith("4") && !national.startsWith("5") && !national.startsWith("6")
        && !national.startsWith("7") && !national.startsWith("9")) return "";
    return "+62" + national;
  }

  private static String stripContactLabels(String value) {
    return value.replaceAll("(?i)\\b(?:no\\.?\\s*hp|hp|handphone|wa|whatsapp|telp|telepon|contact)\\b", " ")
        .replaceAll("^[\\s:;,.-]+|[\\s:;,.-]+$", "")
        .replaceAll("\\s+", " ").trim();
  }

  private static boolean looksLikeAddressLine(String value) {
    return value.matches("(?is).*\\b(?:jl\\.?|jalan|gg\\.?|gang|rt|rw|lk|dusun|desa|kel\\.?|kelurahan|kec\\.?|kecamatan|kab\\.?|kabupaten|prov\\.?|provinsi|no\\.?)\\b.*")
        || POSTAL.matcher(value).find();
  }

  private static boolean containsPhoneLikeSequence(String s) {
    return s.matches(".*(?:\\+?62|0)[0-9OIl|gqSBZs .()/-]{7,}.*");
  }

  private static String removePhoneCandidate(String line, String raw) {
    return line.replace(raw, "").replaceAll("\\s+", " ").trim();
  }

  private static String findPostalCode(String text) {
    Matcher m = POSTAL.matcher(text);
    return m.find() ? m.group() : "";
  }

  /** Matches a canonical region name across harmless whitespace and punctuation variants. */
  private static boolean exactRegionMatches(String text, String region) {
    String target = normalize(region);
    if (target.isEmpty()) return false;
    String[] sourceTokens = text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
    int targetWords = region.trim().split("\\s+").length;
    for (int start = 0; start < sourceTokens.length; start++) {
      for (int count = Math.max(1, targetWords - 1); count <= targetWords + 1; count++) {
        if (start + count > sourceTokens.length) continue;
        StringBuilder candidate = new StringBuilder();
        for (int j = start; j < start + count; j++) candidate.append(normalize(sourceTokens[j]));
        if (candidate.toString().equals(target)) return true;
      }
    }
    return false;
  }

  /** Exact compact matching first, then a bounded edit-distance check for OCR errors. */
  private static boolean regionMatches(String text, String region) {
    if (exactRegionMatches(text, region)) return true;
    String target = normalize(region);
    if (target.isEmpty()) return false;
    String[] sourceTokens = text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
    int targetWords = region.trim().split("\\s+").length;
    int maxDistance = target.length() >= 9 ? 2 : 1;
    for (int start = 0; start < sourceTokens.length; start++) {
      for (int count = Math.max(1, targetWords - 1); count <= targetWords + 1; count++) {
        if (start + count > sourceTokens.length) continue;
        StringBuilder candidate = new StringBuilder();
        for (int j = start; j < start + count; j++) candidate.append(normalize(sourceTokens[j]));
        if (candidate.length() == 0 || Math.abs(candidate.length() - target.length()) > maxDistance) continue;
        if (editDistanceAtMost(candidate.toString(), target, maxDistance)) return true;
      }
    }
    return false;
  }

  private static boolean editDistanceAtMost(String a, String b, int limit) {
    if (Math.abs(a.length() - b.length()) > limit) return false;
    int[] previous = new int[b.length() + 1];
    int[] current = new int[b.length() + 1];
    for (int j = 0; j <= b.length(); j++) previous[j] = j;
    for (int i = 1; i <= a.length(); i++) {
      current[0] = i;
      int rowMin = current[0];
      for (int j = 1; j <= b.length(); j++) {
        int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
        current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
        rowMin = Math.min(rowMin, current[j]);
      }
      if (rowMin > limit) return false;
      int[] swap = previous; previous = current; current = swap;
    }
    return previous[b.length()] <= limit;
  }

  private static String removeRegionComponents(String line, String province, String regency, String district) {
    String result = line;
    for (String region : new String[] {province, regency, district}) {
      if (region == null || region.isEmpty()) continue;
      result = result.replaceAll("(?i)(?<![\\p{L}\\p{N}])" + Pattern.quote(region)
          + "(?![\\p{L}\\p{N}])", " ");
    }
    result = result.replaceAll("(?i)\\b(?:kabupaten|kab\\.|kota|provinsi|prov\\.)\\b", " ");
    return result.replaceAll("[\\s,/:;|\\-]+", " ").trim();
  }

  private static boolean containsIgnoreCase(String text, String part) {
    return text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
  }

  private static String normalize(String s) {
    return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
  }

  private static String firstNonEmpty(String a, String b) { return a == null || a.isEmpty() ? b : a; }
  private static String joinNonEmpty(String... parts) {
    List<String> out = new ArrayList<>();
    for (String p : parts) if (p != null && !p.isEmpty()) out.add(p);
    return String.join("/", out);
  }

  private record PhoneMatch(int lineIndex, String raw, String normalized) {}

  public static final class Result {
    public final String rawOcr, name, contact, mainAddress, secondAddress, role, normalizedOutput, reviewNote;
    Result(String raw, String n, String c, String main, String second, String r, String output, String note) {
      rawOcr=raw; name=n; contact=c; mainAddress=main; secondAddress=second; role=r;
      normalizedOutput=output; reviewNote=note;
    }
  }

  private static final class AddressMatch {
    String province="", regency="", district="", village="", postalCode="";
  }

  /** Opens the bundled Emsifa SQLite dataset read-only. */
  private static final class WilayahDatabase implements AutoCloseable {
    private final SQLiteDatabase db;
    WilayahDatabase(Context context) throws Exception {
      File target = new File(context.getFilesDir(), "wilayah.db");
      if (!target.exists() || target.length() == 0) {
        try (InputStream in = context.getAssets().open("database/wilayah.db");
             FileOutputStream out = new FileOutputStream(target)) {
          byte[] buffer = new byte[8192]; int n;
          while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
          out.getFD().sync();
        }
      }
      db = SQLiteDatabase.openDatabase(target.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    AddressMatch match(String text) {
      AddressMatch best = new AddressMatch();
      String haystack = normalize(text);
      String sql = "SELECT p.name, r.name, d.name " +
          "FROM districts d JOIN regencies r ON r.id=d.regency_id " +
          "JOIN provinces p ON p.id=r.province_id";
      try (Cursor c = db.rawQuery(sql, null)) {
        int bestScore = 0;
        boolean ambiguousDistrict = false;
        while (c.moveToNext()) {
          String p=c.getString(0), r=c.getString(1), d=c.getString(2);
          int score=0;
          if (regionMatches(text, d)) score += 6;
          if (exactRegionMatches(text, r)) score += 3;
          if (exactRegionMatches(text, p)) score += 2;
          if (score > bestScore) {
            bestScore=score; best.province=p; best.regency=r; best.district=d;
            ambiguousDistrict = false;
          } else if (score > 0 && score == bestScore && !d.equals(best.district)) {
            ambiguousDistrict = true;
          }
        }
        if (ambiguousDistrict) best.district = "";
      }
      return best;
    }

    AddressMatch matchPostalCode(String code) {
      AddressMatch found = null;
      String sql = "SELECT p.name,r.name,d.name,v.name,v.postal_code " +
          "FROM villages v JOIN districts d ON d.id=v.district_id " +
          "JOIN regencies r ON r.id=d.regency_id JOIN provinces p ON p.id=r.province_id " +
          "WHERE v.postal_code=?";
      try (Cursor c=db.rawQuery(sql, new String[]{code})) {
        while(c.moveToNext()) {
          AddressMatch row=new AddressMatch();
          row.province=c.getString(0); row.regency=c.getString(1); row.district=c.getString(2);
          row.village=c.getString(3); row.postalCode=c.getString(4);
          if(found==null) found=row;
          else if(!found.district.equals(row.district)) return null; // ambiguous postal code
        }
      }
      return found;
    }
    @Override public void close() { db.close(); }
  }
}