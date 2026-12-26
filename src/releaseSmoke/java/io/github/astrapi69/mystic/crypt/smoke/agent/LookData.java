/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.util.List;

/**
 * The looks of TC-0180 to TC-0182 (#1004): the entry of View &gt; Look and Feel that chooses each,
 * the class {@code UIManager} reports once it is applied, and the package of the classes that draw
 * the components of a window in it. A mixed look shows as a window whose components come from
 * another package than the look's own.
 *
 * @param menuText
 *            the text of the menu entry
 * @param lookClass
 *            the look and feel class
 * @param componentPackage
 *            the package every component's UI class lies in
 * @param dark
 *            whether a window in this look is dark
 */
public record LookData(String menuText, String lookClass, String componentPackage, boolean dark) {

	/** The look of a first start */
	public static final LookData DEFAULT = new LookData("FlatLaf Light",
		"com.formdev.flatlaf.FlatLightLaf", "com.formdev.flatlaf.ui.", false);

	/** The looks TC-0181 and TC-0182 save, in the order the test saves them */
	public static final List<LookData> CHOICES = List.of(
		new LookData(
			"FlatLaf Dark", "com.formdev.flatlaf.FlatDarkLaf", "com.formdev.flatlaf.ui.", true),
		DEFAULT,
		new LookData("Nimbus", "javax.swing.plaf.nimbus.NimbusLookAndFeel",
			"javax.swing.plaf.synth.", false),
		new LookData("Metal", "javax.swing.plaf.metal.MetalLookAndFeel", "javax.swing.plaf.metal.",
			false));
}
