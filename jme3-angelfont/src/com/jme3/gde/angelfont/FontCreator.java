/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.jme3.gde.angelfont;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;

/**
 *
 * @author normenhansen
 */
public abstract class FontCreator {

    private static final Color OPAQUE_WHITE = new Color(0xFFFFFFFF, true);
    private static final Color TRANSPARENT_BLACK = new Color(0x00000000, true);

    public FontCreator() {
    }

    public static AngelFont buildFont(String fontName) {
        return buildFont(fontName, 256);
    }

    public static AngelFont buildFont(String fontName, int bitmapSize) {
        return buildFont(fontName, bitmapSize, 16);
    }

    public static AngelFont buildFont(String fontName, int bitmapSize, int fontSize) {
        return buildFont(fontName, bitmapSize, fontSize, Font.PLAIN);
    }

    public static AngelFont buildFont(String fontName, int bitmapSize, int fontSize, int style) {
        return buildFont(fontName, bitmapSize, fontSize, style, false);
    }

    public static AngelFont buildFont(String fontName, int bitmapSize, int fontSize, int style, boolean debug) {
        return buildFont(fontName, fontName, bitmapSize, fontSize, style, 0, 0, 0, debug);
    }
    
    public static AngelFont buildFont(String fontName, String fileName, int bitmapSize, int fontSize, int style, int paddingX, int paddingY, int letterSpacing, boolean debug) {
        return buildFont(fontName, fileName, bitmapSize, fontSize, style, paddingX, paddingY, letterSpacing, 0, 256, debug);
    }
    
    public static AngelFont buildFont(String fontName, String fileName, int bitmapSize, int fontSize, int style, int paddingX, int paddingY, int letterSpacing, int firstChar, int lastChar, boolean debug) {
        if (firstChar < 0 || lastChar > Character.MAX_VALUE || firstChar > lastChar) {
            throw new IllegalArgumentException("Select an ordered character range from 0 to 65535.");
        }
        var image = new BufferedImage(bitmapSize, bitmapSize, BufferedImage.TYPE_4BYTE_ABGR);
        Graphics2D g = image.createGraphics();
        try {
            Font font = new Font(fontName, style, fontSize);
            g.setFont(font);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(OPAQUE_WHITE);
            g.setBackground(TRANSPARENT_BLACK);
            FontRenderContext context = g.getFontRenderContext();
            FontMetrics metrics = g.getFontMetrics();
            int height = metrics.getHeight() + 2 * paddingY;
            int x = 0;
            int y = 0;
            int count = 0;
            StringBuilder rows = new StringBuilder();
            for (int i = firstChar; i <= lastChar; i++) {
                if (Character.isSurrogate((char) i) || !font.canDisplay(i)) {
                    continue;
                }
                String text = String.valueOf((char) i);
                TextLayout layout = new TextLayout(text, font, context);
                var bounds = layout.getPixelBounds(context, 0, 0);
                int width = bounds.width + 2 * paddingX;
                if (x + width > bitmapSize) {
                    x = 0;
                    y += height;
                }
                if (width > bitmapSize || y + height > bitmapSize) {
                    throw new IllegalArgumentException("Increase the image size or reduce the character range.");
                }
                g.drawString(text, x + paddingX - bounds.x, y + paddingY + metrics.getAscent());
                if (debug) {
                    g.setColor(Color.BLUE);
                    g.drawRect(x, y, width - 1, height - 1);
                    g.setColor(OPAQUE_WHITE);
                }
                rows.append("char id=").append(i)
                        .append("    x=").append(x).append("    y=").append(y)
                        .append("    width=").append(width).append("    height=").append(height)
                        .append("    xoffset=").append(bounds.x)
                        .append("    yoffset=0    xadvance=")
                        .append((int) Math.ceil(layout.getAdvance()) + letterSpacing - 1)
                        .append("    page=0    chnl=0\n");
                count++;
                x += width;
            }
            if (count == 0) {
                throw new IllegalArgumentException("The font has no glyphs in this range.");
            }
            String description = "info face=null "
                    + "size=" + fontSize + " bold=" + (font.isBold() ? 1 : 0)
                    + " italic=" + (font.isItalic() ? 1 : 0) + " charset=\"\" unicode=1 "
                    + "stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\n"
                    + "common lineHeight=" + metrics.getHeight() + " base=" + metrics.getAscent()
                    + " scaleW=" + bitmapSize + " scaleH=" + bitmapSize + " pages=1 packed=0\n"
                    + "page id=0 file=\"" + fileName.replace(" ", "") + ".png\"\n"
                    + "chars count=" + count + "\n" + rows;
            return new AngelFont(image, description);
        } finally {
            g.dispose();
        }
    }
}
