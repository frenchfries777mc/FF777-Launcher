package dev.ff777.launcher.app.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Small line icons drawn with Java2D, so they stay sharp at any scale and need no image files. */
public final class Icons {
    public enum Kind { HOME, INSTANCES, LOGS, SETTINGS, PLUS, PLAY, STOP, FOLDER, MORE, CHECK, REFRESH, TRASH, COPY, USER,
        CONTENT, SEARCH, DOWNLOAD, GAUGE, WARNING, EXTERNAL, LEFT, RIGHT, SERVER, IMAGE, ARCHIVE, UPLOAD, CHART }

    private Icons() {
    }

    /** A blank icon, to keep menu items without a check mark aligned with those that have one. */
    public static Icon empty(int size) {
        return new Icon() {
            @Override
            public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    public static Icon of(Kind kind, int size, Color color) {
        return new LineIcon(kind, size, color);
    }

    private record LineIcon(Kind kind, int size, Color color) implements Icon {
        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }

        @Override
        public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            g.translate(x, y);
            float s = size / 20f;
            g.scale(s, s);
            g.setColor(color);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (kind) {
                case HOME -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(3, 9.5);
                    p.lineTo(10, 3.5);
                    p.lineTo(17, 9.5);
                    p.moveTo(5, 8.5);
                    p.lineTo(5, 16.5);
                    p.lineTo(15, 16.5);
                    p.lineTo(15, 8.5);
                    p.moveTo(8.5, 16.5);
                    p.lineTo(8.5, 12);
                    p.lineTo(11.5, 12);
                    p.lineTo(11.5, 16.5);
                    g.draw(p);
                }
                case INSTANCES -> {
                    g.draw(new RoundRectangle2D.Float(3, 3, 6, 6, 2, 2));
                    g.draw(new RoundRectangle2D.Float(11, 3, 6, 6, 2, 2));
                    g.draw(new RoundRectangle2D.Float(3, 11, 6, 6, 2, 2));
                    g.draw(new RoundRectangle2D.Float(11, 11, 6, 6, 2, 2));
                }
                case LOGS -> {
                    g.draw(new RoundRectangle2D.Float(2.5f, 3.5f, 15, 13, 3, 3));
                    Path2D p = new Path2D.Float();
                    p.moveTo(6, 8);
                    p.lineTo(8.5, 10);
                    p.lineTo(6, 12);
                    p.moveTo(10.5, 12.5);
                    p.lineTo(14, 12.5);
                    g.draw(p);
                }
                case SETTINGS -> {
                    g.draw(new Ellipse2D.Float(7, 7, 6, 6));
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI / 4 * i;
                        g.draw(new java.awt.geom.Line2D.Double(10 + Math.cos(a) * 5.2, 10 + Math.sin(a) * 5.2,
                                10 + Math.cos(a) * 7.4, 10 + Math.sin(a) * 7.4));
                    }
                }
                case PLUS -> {
                    g.draw(new java.awt.geom.Line2D.Float(10, 4, 10, 16));
                    g.draw(new java.awt.geom.Line2D.Float(4, 10, 16, 10));
                }
                case PLAY -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(6, 4);
                    p.lineTo(16, 10);
                    p.lineTo(6, 16);
                    p.closePath();
                    g.fill(p);
                }
                case STOP -> g.fill(new RoundRectangle2D.Float(5, 5, 10, 10, 2, 2));
                case FOLDER -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(2.5, 6);
                    p.lineTo(2.5, 15.5);
                    p.lineTo(17.5, 15.5);
                    p.lineTo(17.5, 7);
                    p.lineTo(9.5, 7);
                    p.lineTo(8, 4.5);
                    p.lineTo(2.5, 4.5);
                    p.closePath();
                    g.draw(p);
                }
                case MORE -> {
                    g.fill(new Ellipse2D.Float(3.5f, 8.5f, 3, 3));
                    g.fill(new Ellipse2D.Float(8.5f, 8.5f, 3, 3));
                    g.fill(new Ellipse2D.Float(13.5f, 8.5f, 3, 3));
                }
                case CHECK -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(4, 10.5);
                    p.lineTo(8, 14.5);
                    p.lineTo(16, 5.5);
                    g.draw(p);
                }
                case CHART -> {
                    g.draw(new java.awt.geom.Line2D.Float(3, 16.5f, 17, 16.5f));
                    g.draw(new java.awt.geom.Line2D.Float(5.5f, 13.5f, 5.5f, 10));
                    g.draw(new java.awt.geom.Line2D.Float(10, 13.5f, 10, 5));
                    g.draw(new java.awt.geom.Line2D.Float(14.5f, 13.5f, 14.5f, 8));
                }
                case REFRESH -> {
                    g.draw(new java.awt.geom.Arc2D.Float(4, 4, 12, 12, 30, 280, java.awt.geom.Arc2D.OPEN));
                    Path2D p = new Path2D.Float();
                    p.moveTo(15.5, 3.5);
                    p.lineTo(15.5, 7.5);
                    p.lineTo(11.5, 7.5);
                    g.draw(p);
                }
                case TRASH -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(3.5, 5.5);
                    p.lineTo(16.5, 5.5);
                    p.moveTo(8, 5.5);
                    p.lineTo(8, 3.5);
                    p.lineTo(12, 3.5);
                    p.lineTo(12, 5.5);
                    p.moveTo(5, 5.5);
                    p.lineTo(6, 16.5);
                    p.lineTo(14, 16.5);
                    p.lineTo(15, 5.5);
                    g.draw(p);
                }
                case COPY -> {
                    g.draw(new RoundRectangle2D.Float(6.5f, 6.5f, 10, 10, 3, 3));
                    Path2D p = new Path2D.Float();
                    p.moveTo(4, 13);
                    p.lineTo(3.5, 13);
                    p.lineTo(3.5, 3.5);
                    p.lineTo(13, 3.5);
                    p.lineTo(13, 4);
                    g.draw(p);
                }
                case USER -> {
                    g.draw(new Ellipse2D.Float(6.5f, 3, 7, 7));
                    Path2D p = new Path2D.Float();
                    p.moveTo(3.5, 17);
                    p.curveTo(4.5, 12, 15.5, 12, 16.5, 17);
                    g.draw(p);
                }
                case CONTENT -> {
                    // A puzzle piece: the usual sign for add-ons.
                    Path2D p = new Path2D.Float();
                    p.moveTo(3.5, 6.5);
                    p.lineTo(7.5, 6.5);
                    p.curveTo(6.5, 2.5, 11.5, 2.5, 10.5, 6.5);
                    p.lineTo(15.5, 6.5);
                    p.lineTo(15.5, 10);
                    p.curveTo(19, 9, 19, 14, 15.5, 13);
                    p.lineTo(15.5, 16.5);
                    p.lineTo(3.5, 16.5);
                    p.closePath();
                    g.draw(p);
                }
                case SEARCH -> {
                    g.draw(new Ellipse2D.Float(3.5f, 3.5f, 10, 10));
                    g.draw(new java.awt.geom.Line2D.Float(12, 12, 16.5f, 16.5f));
                }
                case DOWNLOAD -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(10, 3.5);
                    p.lineTo(10, 12.5);
                    p.moveTo(6, 8.5);
                    p.lineTo(10, 12.5);
                    p.lineTo(14, 8.5);
                    p.moveTo(3.5, 13);
                    p.lineTo(3.5, 16.5);
                    p.lineTo(16.5, 16.5);
                    p.lineTo(16.5, 13);
                    g.draw(p);
                }
                case GAUGE -> {
                    g.draw(new java.awt.geom.Arc2D.Float(2.5f, 4.5f, 15, 15, 0, 180, java.awt.geom.Arc2D.OPEN));
                    g.draw(new java.awt.geom.Line2D.Float(10, 12, 14, 7.5f));
                    g.fill(new Ellipse2D.Float(8.5f, 10.5f, 3, 3));
                    g.draw(new java.awt.geom.Line2D.Float(2.5f, 12, 2.5f, 15));
                    g.draw(new java.awt.geom.Line2D.Float(17.5f, 12, 17.5f, 15));
                }
                case WARNING -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(10, 3);
                    p.lineTo(17.5, 16.5);
                    p.lineTo(2.5, 16.5);
                    p.closePath();
                    g.draw(p);
                    g.draw(new java.awt.geom.Line2D.Float(10, 8, 10, 11.5f));
                    g.fill(new Ellipse2D.Float(9.1f, 13, 1.8f, 1.8f));
                }
                case EXTERNAL -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(9, 4.5);
                    p.lineTo(4.5, 4.5);
                    p.lineTo(4.5, 15.5);
                    p.lineTo(15.5, 15.5);
                    p.lineTo(15.5, 11);
                    p.moveTo(11.5, 3.5);
                    p.lineTo(16.5, 3.5);
                    p.lineTo(16.5, 8.5);
                    p.moveTo(16.5, 3.5);
                    p.lineTo(9.5, 10.5);
                    g.draw(p);
                }
                case SERVER -> {
                    g.draw(new RoundRectangle2D.Float(3, 3.5f, 14, 5.5f, 2, 2));
                    g.draw(new RoundRectangle2D.Float(3, 11, 14, 5.5f, 2, 2));
                    g.fill(new Ellipse2D.Float(5.3f, 5.4f, 1.8f, 1.8f));
                    g.fill(new Ellipse2D.Float(5.3f, 12.9f, 1.8f, 1.8f));
                    g.draw(new java.awt.geom.Line2D.Float(10, 6.25f, 14.5f, 6.25f));
                    g.draw(new java.awt.geom.Line2D.Float(10, 13.75f, 14.5f, 13.75f));
                }
                case IMAGE -> {
                    g.draw(new RoundRectangle2D.Float(2.5f, 4, 15, 12, 3, 3));
                    g.draw(new Ellipse2D.Float(5.5f, 6.5f, 3, 3));
                    Path2D p = new Path2D.Float();
                    p.moveTo(3, 14.5);
                    p.lineTo(8, 10.5);
                    p.lineTo(11, 13);
                    p.lineTo(13.5, 10.5);
                    p.lineTo(17, 13.5);
                    g.draw(p);
                }
                case ARCHIVE -> {
                    g.draw(new RoundRectangle2D.Float(2.5f, 3.5f, 15, 4, 1.5f, 1.5f));
                    Path2D p = new Path2D.Float();
                    p.moveTo(4, 7.5);
                    p.lineTo(4, 16.5);
                    p.lineTo(16, 16.5);
                    p.lineTo(16, 7.5);
                    p.moveTo(8, 11);
                    p.lineTo(12, 11);
                    g.draw(p);
                }
                case UPLOAD -> {
                    Path2D p = new Path2D.Float();
                    p.moveTo(10, 12.5);
                    p.lineTo(10, 3.5);
                    p.moveTo(6, 7.5);
                    p.lineTo(10, 3.5);
                    p.lineTo(14, 7.5);
                    p.moveTo(3.5, 13);
                    p.lineTo(3.5, 16.5);
                    p.lineTo(16.5, 16.5);
                    p.lineTo(16.5, 13);
                    g.draw(p);
                }
                case LEFT, RIGHT -> {
                    Path2D p = new Path2D.Float();
                    boolean left = kind == Kind.LEFT;
                    p.moveTo(left ? 12.5 : 7.5, 4.5);
                    p.lineTo(left ? 7 : 13, 10);
                    p.lineTo(left ? 12.5 : 7.5, 15.5);
                    g.draw(p);
                }
            }
            g.dispose();
        }
    }
}
