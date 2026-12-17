package com.raneddie.editime;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

final class Cloud {
  static final String ID = "https://id.raneddie.com",
      API = "https://editime-raneddie.vercel.app/api/";

  static String encode(byte[] b) {
    return Base64.encodeToString(b, 11);
  }

  static String nonce() {
    byte[] b = new byte[32];
    new SecureRandom().nextBytes(b);
    return encode(b);
  }

  static String challenge(String verifier) throws Exception {
    return encode(
        MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
  }

  static JSONObject call(String url, String token, JSONObject body) throws Exception {
    return call(url, token, body, body == null ? "GET" : "POST");
  }

  static JSONObject call(String url, String token, JSONObject body, String method)
      throws Exception {
    var connection = (HttpURLConnection) new URL(url).openConnection();
    try {
      connection.setInstanceFollowRedirects(false);
      connection.setRequestMethod(method);
      connection.setConnectTimeout(9000);
      connection.setReadTimeout(45000);
      if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);
      if (body != null) {
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        try (var out = connection.getOutputStream()) {
          out.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
      }
      int status = connection.getResponseCode();
      if (status == 401) throw new SecurityException();
      if (status != 200) throw new java.io.IOException("HTTP " + status);
      try (var in =
          new java.io.BufferedReader(
              new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
        StringBuilder buf = new StringBuilder();
        for (String line; (line = in.readLine()) != null; ) buf.append(line);
        return new JSONObject(buf.toString());
      }
    } finally {
      connection.disconnect();
    }
  }

  static String vault(Context ctx, String value) throws Exception {
    var prefs = ctx.getSharedPreferences("session", 0);
    var ks = KeyStore.getInstance("AndroidKeyStore");
    ks.load(null);
    String alias = "editime";
    if (!ks.containsAlias(alias)) {
      var gen = KeyGenerator.getInstance("AES", "AndroidKeyStore");
      gen.init(
          new KeyGenParameterSpec.Builder(alias, 3)
              .setBlockModes("GCM")
              .setEncryptionPaddings("NoPadding")
              .build());
      gen.generateKey();
    }
    var key = ks.getKey(alias, null);
    var cipher = Cipher.getInstance("AES/GCM/NoPadding");
    if (value != null) {
      cipher.init(Cipher.ENCRYPT_MODE, key);
      if (!prefs
          .edit()
          .putString("iv", encode(cipher.getIV()))
          .putString("data", encode(cipher.doFinal(value.getBytes(StandardCharsets.UTF_8))))
          .commit()) throw new java.io.IOException();
      return value;
    }
    if (!prefs.contains("data")) return null;
    cipher.init(
        Cipher.DECRYPT_MODE,
        key,
        new GCMParameterSpec(128, Base64.decode(prefs.getString("iv", ""), 11)));
    return new String(
        cipher.doFinal(Base64.decode(prefs.getString("data", ""), 11)), StandardCharsets.UTF_8);
  }
}
