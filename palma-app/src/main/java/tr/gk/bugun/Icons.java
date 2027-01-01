package tr.gk.bugun;

import android.graphics.*;
import java.util.*;

/**
 * Line drawings in the Dashboard's language: one thin ink line, some parts tinted lilac. All drawn for this app.
 * Shapes are split by ';'. '+' tints the shape, '=' paints it paper-coloured so it covers what is behind.
 * M L C Q Z as in SVG (absolute), O = circle (cx cy r), R = rectangle (x y w h radius).
 */
final class Icons {
  private static final class Shape { final Path path = new Path(); char fill = ' '; }
  private static final Map<String, List<Shape>> CACHE = new HashMap<>();
  private static final Map<String, String> ART = new LinkedHashMap<>();
  private static final Map<String, String> EXTRA = new LinkedHashMap<>();
  private static final String[][] WORDS = {           // first match wins
      {"uyku", "ay"}, {"günce", "kalem"}, {"kitap", "kitap"}, {"zone", "kalp"}, {"kardiyo", "kalp"}, {"kuvvet", "halter"},
      {"bakım", "pompa"}, {"harcama", "cuzdan"}, {"oda", "ev"}, {"su", "damla"}, {"enerji", "simsek"}, {"adım", "ayakkabi"}, {"borç", "kart"}, {"döngü", "dongu"},
      {"protein", "but"}, {"kalori", "alev"}, {"karbonhidrat", "basak"}, {"yağ", "avokado"}, {"kafein", "fincan"}};

  static {
    String s = ""
        + "gun|R 4 5.5 16 14.5 1.5;M 4 10 L 20 10;M 8.5 3.5 L 8.5 7.5;M 15.5 3.5 L 15.5 7.5;+O 12 15 2.2\n"
        + "tik|+O 12 12 8.5;M 8 12.3 L 11 15.3 L 16.2 9.2\n"
        + "kulaklik|M 5 15 L 5 12.5 C 5 8 8 4.5 12 4.5 C 16 4.5 19 8 19 12.5 L 19 15;+R 3.5 13.5 4 6.5 1.8;+R 16.5 13.5 4 6.5 1.8\n"
        + "gazete|M 17.5 9 L 20.5 9 L 20.5 18 C 20.5 19 19.8 19.5 19 19.5 L 16 19.5;R 3.5 5 14 14.5 1;+R 6 8 4.5 4 0;M 12.5 8.5 L 15 8.5;M 12.5 11.5 L 15 11.5;M 6 15 L 15 15;M 6 17 L 12 17\n"
        + "defter|R 5.5 3.5 13.5 17 1.5;+R 9 7 7 3.5 .5;M 3.5 7 L 7 7;M 3.5 12 L 7 12;M 3.5 17 L 7 17\n"
        + "pano|R 5 5 14 15.5 1.5;+R 9 3.5 6 3.5 1;M 8 11 L 9.3 12.3 L 11.5 10;M 13.5 11.3 L 16 11.3;M 8 15.5 L 9.3 16.8 L 11.5 14.5;M 13.5 15.8 L 16 15.8\n"
        + "kapsul|+M 9.17 9.17 L 12.37 5.97 C 16.14 2.2 21.8 7.86 18.03 11.63 L 14.83 14.83 Z;M 9.17 9.17 L 5.97 12.37 C 2.2 16.14 7.86 21.8 11.63 18.03 L 14.83 14.83\n"
        + "elma|+M 12 8 C 9 6 4.8 7.5 4.8 12.5 C 4.8 16.5 7.5 20.5 10 20.5 C 11 20.5 11.3 20 12 20 C 12.7 20 13 20.5 14 20.5 C 16.5 20.5 19.2 16.5 19.2 12.5 C 19.2 7.5 15 6 12 8 Z;M 12 8 C 12 6 12.7 4.5 14.5 3.5\n"
        + "grafik|+R 5.5 12 3.5 8 0;R 10.3 8 3.5 12 0;+R 15 4.5 3.5 15.5 0;M 3.5 20 L 20.5 20\n"
        + "tablet|+O 12 12 7.5;M 6.8 14.5 L 17.2 9.5\n"
        + "ay|+M 18.5 14.5 C 12 16.5 7.5 11 9.8 4.8 C 6 6 3.8 10 4.8 14 C 6.3 20 15.5 21.5 18.5 14.5 Z;M 14.5 4.5 L 18.5 4.5 L 14.5 9 L 18.5 9\n"
        + "kalem|R 4.5 4 12 16.5 1;M 7.5 8.5 L 13.5 8.5;M 7.5 12 L 11 12;+M 19.5 8 L 21.5 10 L 13.5 18 L 11 18.5 L 11.5 16 Z\n"
        + "oynat|R 3.5 5 17 12.5 1.5;+M 10 8.3 L 15 11.3 L 10 14.3 Z;M 8 20.5 L 16 20.5\n"
        + "kitap|+M 12 7 C 10 5.3 7 5 3.5 5.5 L 3.5 18 C 7 17.5 10 18 12 19.5 Z;M 12 7 C 14 5.3 17 5 20.5 5.5 L 20.5 18 C 17 17.5 14 18 12 19.5\n"
        + "kalp|+M 12 20 C 5 15 3.5 12 3.5 9 C 3.5 6.5 5.3 4.8 7.6 4.8 C 9.5 4.8 11.2 5.8 12 7.6 C 12.8 5.8 14.5 4.8 16.4 4.8 C 18.7 4.8 20.5 6.5 20.5 9 C 20.5 12 19 15 12 20 Z;M 6.5 12 L 9.5 12 L 11 9.5 L 13 14.5 L 14.3 12 L 17.5 12\n"
        + "halter|M 8 12 L 16 12;+R 5 7 3 10 .8;+R 16 7 3 10 .8;M 2.8 10 L 2.8 14;M 21.2 10 L 21.2 14\n"
        + "pompa|+R 7 10 10 10.5 2;M 10 10 L 10 7 L 14 7 L 14 10;M 12 7 L 12 4 L 8 4;M 10 15 L 14 15\n"
        + "cuzdan|M 5 7 L 16 4 L 17 7;R 3.5 7 17 12.5 1.5;+R 14 11.3 6.5 4 .8\n"
        + "ev|+M 4 11 L 12 4 L 20 11 L 20 20 L 4 20 Z;=R 10 14 4 6 0\n"
        + "basak|M 12 21 L 12 9;+M 12 9 C 9 7.5 9.5 4.5 12 3 C 14.5 4.5 15 7.5 12 9 Z;+M 12 14 C 8.5 14 6.8 12 6.8 9 C 9.8 9 11.7 11 12 14 Z;+M 12 14 C 15.5 14 17.2 12 17.2 9 C 14.2 9 12.3 11 12 14 Z;+M 12 19 C 8.5 19 6.8 17 6.8 14 C 9.8 14 11.7 16 12 19 Z;+M 12 19 C 15.5 19 17.2 17 17.2 14 C 14.2 14 12.3 16 12 19 Z\n"
        + "gunes|+O 12 12 4;M 12 3 L 12 5.5;M 12 18.5 L 12 21;M 3 12 L 5.5 12;M 18.5 12 L 21 12;M 5.6 5.6 L 7.4 7.4;M 16.6 16.6 L 18.4 18.4;M 5.6 18.4 L 7.4 16.6;M 16.6 7.4 L 18.4 5.6\n"
        + "balik|M 16 12 L 20.8 8.3 L 20.8 15.7 Z;+M 3.2 12 C 6.5 7 13 7 16.5 12 C 13 17 6.5 17 3.2 12 Z;O 7.3 11.2 .5;M 10.5 9.5 C 11.5 11 11.5 13 10.5 14.5\n"
        + "dongu|O 12 12.5 7.5;+O 12 5 2.3;+O 18.5 16.2 2.3;+O 5.5 16.2 2.3\n"
        + "meyve|M 8.3 11.5 C 9 8 11 5 14 4;M 15.8 11 C 15.5 8 15 6 14 4;+M 14 4 C 17 3 19.5 4 20.5 6 C 17.5 7.5 15 6.5 14 4 Z;+O 8.3 15.7 4.2;+O 16 15.2 4.2\n"
        + "tabletler|O 15.8 8.3 4.5;+O 9 14.3 5.2;M 5.7 16.3 L 12.3 12.3\n"
        + "mikrop|+R 3.5 7.5 9 4.8 2.4;R 11.5 14 9 4.8 2.4;O 16.8 7.5 1.3;+O 6.8 17 1.6\n"
        + "damla|+M 12 3.5 C 8 9 5.5 12 5.5 15 C 5.5 18.5 8.3 20.8 12 20.8 C 15.7 20.8 18.5 18.5 18.5 15 C 18.5 12 16 9 12 3.5 Z;M 8.8 15 C 8.8 16.8 10 17.8 11.5 18\n"
        + "simsek|+M 13.5 3 L 5.5 13.5 L 11 13.5 L 10 21 L 18.5 10 L 12.5 10 Z\n"
        + "ayakkabi|+M 3.5 15.5 L 3.5 7.5 C 5 9.5 7 9.5 8.8 7 C 10.5 10.5 14 12 18 12.3 C 20 12.6 20.8 13.5 20.6 15.5 Z;M 3.5 15.5 L 3.5 18 L 20.6 18 L 20.6 15.5;M 11 11.3 L 12.3 9.6;M 13.5 12.6 L 14.6 10.9\n"
        + "kart|R 3 6 18 12.5 1.5;+R 3 9 18 3 0;M 6 15.5 L 10 15.5\n"
        + "but|+M 10 14.5 C 6.8 11.3 8.5 4 14.5 3.5 C 19 3.2 21 6 20.5 9.5 C 20 15 13 17.3 10 14.5 Z;M 9.1 13.3 L 6.2 16.2 C 4.8 15.4 3 16.6 3.6 18.2 C 3.9 19 4.6 19.2 5 19.2 C 5 19.9 5.4 20.5 6.1 20.6 C 7.7 20.9 8.6 19.2 7.8 17.9 L 10.7 15;M 15.8 6 C 17.5 6 18.4 7.2 18.2 8.9\n"
        + "yumurta|+M 12 3.5 C 8 3.5 5.5 10 5.5 14 C 5.5 18 8.3 20.5 12 20.5 C 15.7 20.5 18.5 18 18.5 14 C 18.5 10 16 3.5 12 3.5 Z;M 8.5 14 C 8.5 11.5 9.3 9.5 10.3 8\n"
        + "alev|+M 12 3 C 13 7 18 9 18 14.5 C 18 18.3 15.3 21 12 21 C 8.7 21 6 18.3 6 14.5 C 6 12 7.5 10.5 8.5 9 C 9 10.5 9.8 11 10.5 11 C 11.5 9 11 6 12 3 Z;M 12 21 C 9.8 21 9 19 9.3 17.5 C 9.7 16 11.5 15.5 12 13.5 C 13.5 15 14.8 16.5 14.7 18.3 C 14.6 20 13.5 21 12 21 Z\n"
        + "avokado|+M 12 3 C 9.8 3 9.3 5.5 8.6 8 C 8 10 6 11.5 6 14.8 C 6 18.3 8.7 21 12 21 C 15.3 21 18 18.3 18 14.8 C 18 11.5 16 10 15.4 8 C 14.7 5.5 14.2 3 12 3 Z;=O 12 15 2.9\n"
        + "fincan|+M 5 9 L 16 9 L 16 15 C 16 18 14 19.5 10.5 19.5 C 7 19.5 5 18 5 15 Z;M 16 10.5 C 20 10 20 15.5 16 15;M 8.5 6.5 C 7.5 5.5 9.5 4.5 8.5 3.5;M 12.5 6.5 C 11.5 5.5 13.5 4.5 12.5 3.5\n"
        + "yildiz|+M 12 3.5 L 14.5 9 L 20.5 9.7 L 16 13.7 L 17.3 19.7 L 12 16.6 L 6.7 19.7 L 8 13.7 L 3.5 9.7 L 9.5 9 Z\n"
        + "yil|R 4 4 16 16 1.5;+R 9.3 9.3 5.4 5.4 0;M 9.3 4 L 9.3 20;M 14.7 4 L 14.7 20;M 4 9.3 L 20 9.3;M 4 14.7 L 20 14.7\n"
        + "hafta|R 3 7 18 10.5 1;+R 10 7 4 10.5 0;M 6.5 7 L 6.5 17.5;M 17.5 7 L 17.5 17.5\n"
        + "cark|O 12 12 8.5;+O 12 12 3;M 12 3.5 L 12 9;M 12 15 L 12 20.5;M 3.5 12 L 9 12;M 15 12 L 20.5 12;M 6 6 L 9.9 9.9;M 14.1 14.1 L 18 18;M 6 18 L 9.9 14.1;M 14.1 9.9 L 18 6\n"
        + "kaset|R 3 6 18 12.5 1.5;+O 8.5 11.5 2.1;+O 15.5 11.5 2.1;M 7 18.5 L 8.5 15.8 L 15.5 15.8 L 17 18.5\n"
        + "kep|M 6.5 11.5 L 6.5 16 C 9 18.5 15 18.5 17.5 16 L 17.5 11.5;+M 12 5 L 21.5 9.5 L 12 14 L 2.5 9.5 Z;M 21.5 9.5 L 21.5 15\n"
        + "canta|R 3.5 8 17 11.5 1.5;M 9 8 L 9 5 L 15 5 L 15 8;M 3.5 13 L 20.5 13;+R 10.2 11.5 3.6 3.2 .4\n"
        + "ruj|+M 9.5 10 L 9.5 5.5 L 14.5 3.5 L 14.5 10 Z;R 8.5 10 7 3.5 0;R 7.5 13.5 9 7 .8\n"
        + "ampul|+M 9 16 C 9 13.5 6 12.5 6 9 C 6 5.5 8.8 3.5 12 3.5 C 15.2 3.5 18 5.5 18 9 C 18 12.5 15 13.5 15 16 Z;M 9.5 18.3 L 14.5 18.3;M 10.5 20.6 L 13.5 20.6\n"
        + "raf|R 4 4.5 4 15.5 .3;+R 8 7 4 13 .3;M 13.5 7.5 L 17 6.5 L 20.5 19 L 17 20 Z;M 3 20 L 21 20\n"
        + "ekran|R 3 5 18 12 1.5;+M 10.3 8.3 L 14.8 11 L 10.3 13.7 Z;M 8.5 20 L 15.5 20;M 12 17 L 12 20\n"
        + "fis|+M 5.5 3.5 L 7.1 5 L 8.8 3.5 L 10.4 5 L 12 3.5 L 13.6 5 L 15.3 3.5 L 16.9 5 L 18.5 3.5 L 18.5 20.5 L 16.9 19 L 15.3 20.5 L 13.6 19 L 12 20.5 L 10.4 19 L 8.8 20.5 L 7.1 19 L 5.5 20.5 Z;M 8.5 9 L 15.5 9;M 8.5 12 L 15.5 12;M 8.5 15 L 12.5 15\n"
        + "klasor|+R 4 3.5 6.5 17 .5;+R 13.5 3.5 6.5 17 .5;M 5.8 7 L 8.7 7;M 15.3 7 L 18.2 7;O 7.2 16.5 1.2;O 16.8 16.5 1.2\n"
        + "nota|+O 7.5 17.5 2.7;+O 17 15.5 2.7;M 10.2 17.5 L 10.2 6 L 19.7 4 L 19.7 15.5;M 10.2 9.5 L 19.7 7.5\n"
        + "ayrac|+M 7 3.5 L 17 3.5 L 17 20.5 L 12 16 L 7 20.5 Z\n"
        + "ayar|M 4 7 L 20 7;M 4 12 L 20 12;M 4 17 L 20 17;+O 9 7 2;+O 15.5 12 2;+O 8 17 2\n"
        + "bulut|+M 7 18 C 3.5 18 3 13.5 6.3 13 C 6 8.5 12 7 13.8 10.8 C 17 9.8 19.5 12 18.8 14.2 C 21 15 20.5 18 18 18 Z\n"
        + "parcali|=O 15.5 8 3.5;M 15.5 2 L 15.5 3.3;M 21.5 8 L 20.2 8;M 19.8 3.8 L 18.8 4.8;M 11.2 3.8 L 12.2 4.8;+M 7 19 C 3.5 19 3 14.5 6.3 14 C 6 9.5 12 8 13.8 11.8 C 17 10.8 19.5 13 18.8 15.2 C 21 16 20.5 19 18 19 Z\n"
        + "yagmur|+M 7 14 C 3.5 14 3 9.5 6.3 9 C 6 4.5 12 3 13.8 6.8 C 17 5.8 19.5 8 18.8 10.2 C 21 11 20.5 14 18 14 Z;M 8 16.5 L 7 19.5;M 12.5 16.5 L 11.5 19.5;M 17 16.5 L 16 19.5\n"
        + "kar|+M 7 14 C 3.5 14 3 9.5 6.3 9 C 6 4.5 12 3 13.8 6.8 C 17 5.8 19.5 8 18.8 10.2 C 21 11 20.5 14 18 14 Z;O 8 17.5 .8;O 12.5 19.5 .8;O 17 17.5 .8\n"
        + "sis|M 4 8 L 16 8;M 7 12 L 20 12;M 4 16 L 14 16;M 17 16 L 19 16\n"
        + "ses|+M 4 9.5 L 7.5 9.5 L 12 5.5 L 12 18.5 L 7.5 14.5 L 4 14.5 Z;M 15 9.5 C 16.3 11 16.3 13 15 14.5;M 17.8 7 C 20.6 10 20.6 14 17.8 17\n"
        // drinks, 44 x 54, in layers: coffee, milk coffee, milk, matcha
        + "i1|=M 8 14 L 32 14 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;#M 8 19 L 32 19 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;M 8 14 L 32 14 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;M 32 20 L 36 20 C 42.5 20 42.5 32 36 32 L 32 32;M 15 9.5 C 13 7 17 6 15 3;M 24 9.5 C 22 7 26 6 24 3\n"
        + "i2|=M 8 14 L 32 14 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;~M 8 19 L 32 19 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;_M 8 26 C 13 22 16 29 20 26 C 24 23 27 23.5 32 25.5 L 32 30 C 28 28 25 33 21 31.5 C 17 30 14 27.5 8 30 Z;M 8 14 L 32 14 L 32 44 C 32 46.5 30.5 48 28 48 L 12 48 C 9.5 48 8 46.5 8 44 Z;M 32 20 L 36 20 C 42.5 20 42.5 32 36 32 L 32 32;M 15 9.5 C 13 7 17 6 15 3;M 24 9.5 C 22 7 26 6 24 3\n"
        + "i3|=M 5 27 L 33 27 C 33 37 28 45 23 45 L 15 45 C 10 45 5 37 5 27 Z;#M 5.7 32 L 32.3 32 C 31 39.5 27 45 23 45 L 15 45 C 11 45 7 39.5 5.7 32 Z;=M 5 27 C 5 20 11 20 12.5 18.5 C 15.5 15 22.5 15 25.5 18.5 C 27 20 33 20 33 27 Z;M 5 27 L 33 27 C 33 37 28 45 23 45 L 15 45 C 10 45 5 37 5 27 Z;M 32.3 30.5 L 35.3 30.5 C 40.6 30.5 40.6 38.5 35.3 38.5 L 30.3 38.5;M 3 49.5 L 35 49.5;#O 14 22.5 1;#O 19 20 1;#O 24 22.5 1;#O 19 24 1\n"
        + "i4|=M 10 6 L 34 6 L 31 49 L 13 49 Z;#M 10.8 18 L 33.2 18 L 32.4 29 L 11.6 29 Z;~M 11.6 29 L 32.4 29 L 31.7 38.5 L 12.3 38.5 Z;M 10 6 L 34 6 L 31 49 L 13 49 Z;M 10.5 12.5 L 33.5 12.5\n"
        + "i5|=M 10 10 L 34 10 L 31 49 L 13 49 Z;^M 10.5 16 L 33.5 16 L 32.3 31.5 C 28 34.5 26 29 22 31.5 C 18 34 16 32.5 11.7 31 Z;M 10 10 L 34 10 L 31 49 L 13 49 Z;=M 22 26 C 17.5 25 17 20.5 21 17.5 C 25 19.5 26 24 22 26 Z;M 22 26 C 21.7 23.5 21.4 22 21 20.5;M 26 10 L 29.5 2.5 L 33.5 2.500\n"
        // page scenes, 120 x 66, standing on the masthead rule
        + "s1|+M 8 66 L 11 46 L 29 46 L 32 66 Z;M 8 46 L 32 46;M 20 46 C 20 34 17 26 10 20;M 20 46 C 21 32 25 24 32 19;M 20 46 L 20 14;+M 10 20 C 3 20 1 14 2 9 C 8 10 11 14 10 20 Z;+M 32 19 C 39 19 41 13 40 8 C 34 9 31 13 32 19 Z;=M 20 14 C 15 11 15 5 20 1 C 25 5 25 11 20 14 Z;R 50 12 40 54 2;M 50 22 L 90 22;+O 58 32 3;M 65 32 L 83 32;+O 58 43 3;M 65 43 L 80 43;O 58 54 3;M 65 54 L 83 54;M 60 8 L 60 15;M 70 8 L 70 15;M 80 8 L 80 15;+M 100 66 L 100 30 L 104 22 L 108 30 L 108 66 Z;M 100 32 L 108 32\n"
        + "s2|R 6 18 30 48 4;+R 9 6 24 12 2;+R 6 32 30 20 0;M 12 39 L 30 39;M 12 45 L 24 45;M 15 9 L 15 15;M 21 9 L 21 15;M 27 9 L 27 15;M 52 26 L 55 66 L 79 66 L 82 26 Z;+M 53.2 40 L 55 66 L 79 66 L 80.8 40 Z;M 53.2 40 C 60 37 66 43 73 40 C 76 39 79 39 80.8 40;+R 90 56 24 10 5;M 102 56 L 102 66;O 99 46 6;M 95 48 L 103 44\n"
        + "s3|R 4 22 62 44 3;+O 26 44 16;=O 26 44 5;O 26 44 1;M 56 30 L 56 46 L 44 54;+O 56 29 3;M 50 60 L 60 60;M 78 48 L 78 42 C 78 28 110 28 110 42 L 110 48;+R 74 46 9 18 4;+R 105 46 9 18 4;M 84 12 L 84 22;O 81.5 22.5 2.5;M 84 12 L 94 9 L 94 19;O 91.5 19.5 2.5\n"
        + "s4|R 6 56 62 10 1;+R 10 46 56 10 1;M 16 51 L 50 51;M 12 61 L 40 61;=M 14 46 L 20 10 L 66 10 L 60 46 Z;+M 25 16 L 42 16 L 40 28 L 23 28 Z;M 47 17 L 60 17;M 46 22 L 59 22;M 45 27 L 58 27;M 22 34 L 57 34;M 21 39 L 48 39;+R 78 26 9 40 .5;M 78 32 L 87 32;M 78 60 L 87 60;=R 87 18 10 48 .5;M 87 24 L 97 24;M 87 60 L 97 60;+M 98.500 30 L 106.500 27.500 L 117 64 L 109 66 Z;M 100.200 36 L 108.200 33.500\n"
        // what stands beside the books, one unit = one dp, on the board at the lower edge: 72 x 27 and 60 x 84
        + "gozluk|M 5 13 C 7 3 13 2 22 4;M 51 12 C 55 3 61 2 69 5;+O 14.500 16.500 10;+O 42 16.500 10;M 24.300 14.500 C 26.500 11.500 30 11.500 32.200 14.500;M 9.500 15 C 10 12.500 11.500 11.300 13.500 11;M 37 15 C 37.500 12.500 39 11.300 41 11\n"
        + "lamba|=M 29 78 L 29 30 L 32 30 L 32 78 Z;+M 8 34 C 8 12 53 12 53 34 Z;M 30.500 17.500 L 30.500 13;O 30.500 11.500 1.500;M 43 34 L 43 45;O 43 47 1.800;+M 14 84 C 14 79 20 78 24 78 L 37 78 C 41 78 47 79 47 84 Z\n"
        + "s5|=M 6 24 C 20 18 34 20 44 28 L 44 64 C 34 57 20 56 6 61 Z;+M 44 28 C 54 20 68 18 82 24 L 82 61 C 68 56 54 57 44 64 Z;M 13 33 C 21 30 30 31 37 35;M 13 41 C 21 38 30 39 37 43;M 13 49 C 21 46 30 47 37 51;M 52 35 C 59 31 67 30 75 33;M 52 43 C 59 39 67 38 75 41;M 92 66 L 90 44 L 114 44 L 112 66 Z;+M 96 44 L 92 14 L 96 7 L 100 13 L 102 44 Z;M 92 14 L 100 13;M 107 44 L 112 18;M 104.5 44 L 109.5 17.5 C 110 14 114 15 113.7 18.5 L 109.5 44\n";
    for (String l : s.split("\n")) { int i = l.indexOf('|'); ART.put(l.substring(0, i), l.substring(i + 1)); }
  }

  /** "word | icon" lines from the private data repository: names that do not belong in public code. */
  static void words(String text) {
    for (String l : text.split("\n")) { String[] p = l.split("\\|"); if (l.startsWith("#")) continue;
      if (p.length == 2) EXTRA.put(p[0].trim(), p[1].trim()); else if (p.length == 3) try { PILLS.put(p[0].trim(), new Object[] {p[1].trim(), Color.parseColor(p[2].trim())}); } catch (IllegalArgumentException e) { /* no such colour */ } }
  }
  private static final Map<String, Object[]> PILLS = new LinkedHashMap<>();   // word -> shape (obl, kap, yum, yuv), colour

  /** A supplement as it looks: its tablets or capsules, as many as are taken, right-aligned at x. False when the word is not known. */
  /** Turkish lower case with every i dotted: "Immun" is not a Turkish word. */
  static String lower(String s) { return s.toLowerCase(new Locale("tr", "TR")).replace('ı', 'i'); }
  static boolean pills(Canvas c, String name, int n, float x, float cy, float width, float stroke, int ink) {
    String t = lower(name); Object[] q = null;
    for (Map.Entry<String, Object[]> e : PILLS.entrySet()) if (t.contains(lower(e.getKey()))) { q = e.getValue(); break; }
    if (q == null) return false;
    String s = (String) q[0]; boolean round = s.equals("yuv"), cap = s.equals("kap"); n = Math.max(1, Math.min(round ? 6 : 3, n));
    float w = round ? 16 : s.equals("yum") ? 34 : s.equals("obl") ? 28 : 36, h = cap ? 14 : 16, k = Math.min(width / 54, width / (n * w + (n - 1) * 2));
    Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG); f.setColor((Integer) q[1]); l.setColor(ink); l.setStyle(Paint.Style.STROKE); l.setStrokeWidth(stroke);
    for (int i = n - 1; i >= 0; i--, x -= (w + 2) * k) {
      RectF r = new RectF(x - w * k + stroke, cy - h * k / 2 + (round ? stroke : 0), x - stroke, cy + h * k / 2 - (round ? stroke : 0)); float a = r.height() / 2;
      c.drawRoundRect(r, a, a, f); c.drawRoundRect(r, a, a, l);
      if (cap) c.drawLine(r.centerX(), r.top, r.centerX(), r.bottom, l);
      else if (s.equals("yum")) { l.setColor(Color.WHITE); c.drawLine(r.left + a, r.top + a * .6f, r.centerX(), r.top + a * .6f, l); l.setColor(ink); }
      else if (!round) c.drawLine(r.centerX(), r.top + a * .5f, r.centerX(), r.bottom - a * .5f, l);
    }
    return true;
  }

  private static final int COFFEE = 0xFF4A3B33, MILKY = 0xFFB39C88, MATCHA = 0xFFA8C17C;

  static String forName(String label) {
    String t = lower(label);
    for (Map.Entry<String, String> e : EXTRA.entrySet()) if (t.contains(lower(e.getKey()))) return e.getValue();
    for (String[] w : WORDS) if (t.startsWith(lower(w[0])) || t.contains(" " + lower(w[0]))) return w[1];
    return "";
  }

  /** Draws at x, y (top left); unit = size of one drawing unit in pixels, stroke in pixels. */
  static void draw(Canvas c, String name, float x, float y, float unit, float stroke, int ink, int tint, int paper) {
    List<Shape> l = CACHE.get(name);
    if (l == null) { String a = ART.get(name); if (a == null) return; CACHE.put(name, l = parse(a)); }
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStrokeWidth(stroke / unit); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND);
    c.save(); c.translate(x, y); c.scale(unit, unit);
    for (Shape s : l) {
      if (s.fill != ' ') { p.setStyle(Paint.Style.FILL); p.setColor(s.fill == '+' ? tint : s.fill == '^' ? MATCHA : s.fill == '#' ? COFFEE : s.fill == '~' ? MILKY : paper); c.drawPath(s.path, p); if ("#~_^".indexOf(s.fill) >= 0) continue; }   // a layer has no outline
      p.setStyle(Paint.Style.STROKE); p.setColor(ink); c.drawPath(s.path, p);
    }
    c.restore();
  }

  private static List<Shape> parse(String art) {
    List<Shape> l = new ArrayList<>();
    for (String t : art.split(";")) {
      Shape s = new Shape(); if ("+=#~_^".indexOf(t.charAt(0)) >= 0) { s.fill = t.charAt(0); t = t.substring(1); }
      String[] p = t.trim().split(" +"); int i = 0;
      while (i < p.length) {
        char k = p[i++].charAt(0); int n = k == 'Z' ? 0 : k == 'M' || k == 'L' ? 2 : k == 'O' ? 3 : k == 'Q' ? 4 : k == 'R' ? 5 : 6;
        float[] v = new float[n]; for (int j = 0; j < n; j++) v[j] = Float.parseFloat(p[i++]);
        switch (k) {
          case 'M': s.path.moveTo(v[0], v[1]); break;
          case 'L': s.path.lineTo(v[0], v[1]); break;
          case 'Q': s.path.quadTo(v[0], v[1], v[2], v[3]); break;
          case 'C': s.path.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
          case 'O': s.path.addCircle(v[0], v[1], v[2], Path.Direction.CW); break;
          case 'R': s.path.addRoundRect(v[0], v[1], v[0] + v[2], v[1] + v[3], v[4], v[4], Path.Direction.CW); break;
          default: s.path.close();
        }
      }
      l.add(s);
    }
    return l;
  }
}
