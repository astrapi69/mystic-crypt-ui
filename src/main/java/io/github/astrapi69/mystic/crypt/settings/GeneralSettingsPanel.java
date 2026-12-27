/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.settings;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.Arrays;

import javax.swing.*;
import javax.swing.plaf.metal.MetalLookAndFeel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.clipboard.ClipboardClearDecision;
import io.github.astrapi69.mystic.crypt.lock.IdleLockDecision;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMCheckBox;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMSpinner;

/**
 * The "General" tab of the settings dialog: choose the Swing look and feel (applied live), written
 * straight into the shared {@link MysticCryptSettings} so the dialog can persist it when it closes.
 * The language is written there as well and takes effect at the next start (#150), since the texts
 * of a run are read once.
 * <p>
 * That settings object is the model of this panel: the combo boxes are bound to it, so a choice is
 * in the model the moment it is made, and the look-and-feel switch reads the name from there
 * instead of asking a combo box what it currently shows.
 */
public class GeneralSettingsPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The settings this panel edits; the combo boxes below write into it */
	private final transient MysticCryptSettings settings;

	private final JMComboBox<String, ?> cmbLookAndFeel = new JMComboBox<>(
		installedLookAndFeelNames());

	private final JMComboBox<FrameMode, EnumComboBoxModel<FrameMode>> cmbViewMode = new JMComboBox<>(
		new EnumComboBoxModel<>(FrameMode.class));

	private final JMComboBox<InterfaceLanguage, EnumComboBoxModel<InterfaceLanguage>> cmbLanguage = new JMComboBox<>(
		new EnumComboBoxModel<>(InterfaceLanguage.class));

	private final JMCheckBox chkTooltipsEnabled = new JMCheckBox(
		Messages.getString("settings.general.checkbox.tooltips", "Show tooltips"));

	/**
	 * The idle timeout in minutes, 0 meaning off. A spinner rather than a free text field so a
	 * settings value that cannot lock at all - a negative one, a typo - cannot be entered here
	 */
	private final JMCheckBox chkSaveWhenLocking = new JMCheckBox();

	private final JMCheckBox chkRememberKeyFiles = new JMCheckBox();

	private final JMSpinner<Integer> spnAutoLockMinutes = new JMSpinner<>(new SpinnerNumberModel(
		IdleLockDecision.DEFAULT_TIMEOUT_MINUTES, IdleLockDecision.OFF, 480, 1));

	/**
	 * After how many further minutes a locked vault is closed, 0 meaning off. Same shape as the
	 * spinner above and for the same reason: a value that cannot close at all must not be typeable
	 */
	private final JMSpinner<Integer> spnCloseLockedMinutes = new JMSpinner<>(new SpinnerNumberModel(
		IdleLockDecision.DEFAULT_CLOSE_LOCKED_MINUTES, IdleLockDecision.OFF, 480, 1));

	/**
	 * How many seconds after a copy the clipboard clears itself, 0 meaning off. Same shape as the
	 * two spinners above, for the same reason
	 */
	private final JMSpinner<Integer> spnClipboardClearSeconds = new JMSpinner<>(
		new SpinnerNumberModel(ClipboardClearDecision.DEFAULT_CLEAR_AFTER_SECONDS,
			ClipboardClearDecision.OFF, 300, 1));

	/**
	 * Instantiates a new {@link GeneralSettingsPanel} over the settings it edits
	 *
	 * @param settings
	 *            the settings this panel reads from and writes into
	 */
	public GeneralSettingsPanel(MysticCryptSettings settings)
	{
		super(new BorderLayout());
		this.settings = settings;

		cmbLookAndFeel.setName("cmbLookAndFeel");
		cmbLanguage.setName("cmbLanguage");
		cmbLanguage.setRenderer(new NamedChoiceRenderer());
		cmbLanguage.setToolTipText(Messages.getString("settings.general.tooltip.language",
			"the language of the application's windows; the running application keeps the one it "
				+ "started with"));
		cmbViewMode.setName("cmbViewMode");
		cmbViewMode.setRenderer(new NamedChoiceRenderer());
		cmbViewMode.setToolTipText(Messages.getString("settings.general.tooltip.view.mode",
			"whether the application opens as a desktop-style window manager or a single panel"));
		chkTooltipsEnabled.setName("chkTooltipsEnabled");
		chkSaveWhenLocking.setName("chkSaveWhenLocking");
		chkSaveWhenLocking.setToolTipText(Messages.getString(
			"settings.general.tooltip.save.on.lock",
			"whether locking writes pending changes to the file; off by default, so a timer never "
				+ "commits a change you had not decided about"));
		chkRememberKeyFiles.setName("chkRememberKeyFiles");
		chkRememberKeyFiles.setToolTipText(Messages.getString(
			"settings.general.tooltip.remember.key.files",
			"whether the sign-in dialog and the KeePass dialogs remember key files; when off, no key "
				+ "file path is written to the files of the application's configuration directory "
				+ "(the remembered sign-in and the remembered KeePass paths), and the ones already "
				+ "there are removed, except in a copy kept aside as .unreadable-*, which you can "
				+ "delete; the vault keeps the key file paths it was opened with"));
		spnAutoLockMinutes.setName("spnAutoLockMinutes");
		spnCloseLockedMinutes.setName("spnCloseLockedMinutes");
		spnCloseLockedMinutes.setToolTipText(Messages.getString(
			"settings.general.tooltip.close.locked",
			"after how many further minutes a locked database is closed, so its decrypted content "
				+ "leaves memory; 0 turns it off"));
		spnAutoLockMinutes.setToolTipText(Messages.getString("settings.general.tooltip.auto.lock",
			"after how many idle minutes the workspace locks itself; 0 turns it off"));
		spnClipboardClearSeconds.setName("spnClipboardClearSeconds");
		spnClipboardClearSeconds.setToolTipText(Messages.getString(
			"settings.general.tooltip.clipboard.clear",
			"after how many seconds a copied password or user name is cleared from the clipboard "
				+ "again, if nothing else was copied meanwhile; 0 turns it off"));
		bindComponents();
		// added after the binding on purpose: binding selects what the settings already hold, and
		// that must not switch the look and feel while the dialog is still being built
		cmbLookAndFeel.addActionListener(
			e -> applyLookAndFeel(GeneralSettingsPanel.this.settings.getLookAndFeel(),
				GeneralSettingsPanel.this.settings.getMetalTheme()));
		// same reasoning as the look-and-feel listener above: added after binding, so building the
		// panel does not itself flip the shared ToolTipManager
		chkTooltipsEnabled.addActionListener(
			e -> applyTooltipsEnabled(GeneralSettingsPanel.this.settings.isTooltipsEnabled()));

		JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
		form.add(new JLabel(
			Messages.getString("settings.general.label.look.and.feel", "Look and feel:")));
		form.add(cmbLookAndFeel);
		form.add(new JLabel(Messages.getString("settings.general.label.language",
			"Language (from the next start on):")));
		form.add(cmbLanguage);
		form.add(new JLabel(Messages.getString("settings.general.label.view", "View:")));
		form.add(cmbViewMode);
		form.add(new JLabel(Messages.getString("settings.general.label.tooltips", "Tooltips:")));
		form.add(chkTooltipsEnabled);
		form.add(new JLabel(
			Messages.getString("settings.general.label.save.on.lock", "Save when locking:")));
		form.add(chkSaveWhenLocking);
		form.add(new JLabel(
			Messages.getString("settings.general.remember.key.files", "Remember key files:")));
		form.add(chkRememberKeyFiles);
		form.add(new JLabel(Messages.getString("settings.general.label.auto.lock",
			"Lock after idle minutes (0 = off):")));
		form.add(spnAutoLockMinutes);
		form.add(new JLabel(Messages.getString("settings.general.label.close.locked",
			"Close a locked database after minutes (0 = off):")));
		form.add(spnCloseLockedMinutes);
		form.add(new JLabel(Messages.getString("settings.general.label.clipboard.clear",
			"Clear a copied password after seconds (0 = off):")));
		form.add(spnClipboardClearSeconds);
		add(form, BorderLayout.NORTH);
	}

	/** Shows a language and a view by their names, and everything else as it is */
	private static final class NamedChoiceRenderer extends DefaultListCellRenderer
	{

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object value,
			final int index, final boolean selected, final boolean focused)
		{
			Object shown = switch (value)
			{
				case InterfaceLanguage language -> nameOf(language);
				case FrameMode viewMode -> nameOf(viewMode);
				case null, default -> value;
			};
			return super.getListCellRendererComponent(list, shown, index, selected, focused);
		}
	}

	/** The name of a view, which the constant of the code is not */
	private static String nameOf(final FrameMode viewMode)
	{
		return switch (viewMode)
		{
			case APPLICATION_PANEL -> Messages.getString("settings.general.view.single.panel",
				"Single panel");
			case DESKTOP_PANE -> Messages.getString("settings.general.view.desktop",
				"Desktop with windows");
		};
	}

	/**
	 * The name of a language in its own words, so whoever does not read the present one finds it
	 */
	private static String nameOf(final InterfaceLanguage language)
	{
		return switch (language)
		{
			case SYSTEM -> Messages.getString("settings.general.language.system",
				"System language");
			case ENGLISH -> "English";
			case GERMAN -> "Deutsch";
		};
	}

	/**
	 * Binds every component to the settings object, so that a choice lands there as it is made and
	 * the components start on what the settings already hold
	 */
	private void bindComponents()
	{
		cmbLookAndFeel
			.setPropertyModel(LambdaModel.of(settings::getLookAndFeel, settings::setLookAndFeel));
		cmbLanguage.setPropertyModel(
			LambdaModel.of(settings::getInterfaceLanguage, settings::setInterfaceLanguage));
		cmbViewMode.setPropertyModel(LambdaModel.of(settings::getViewMode, settings::setViewMode));
		chkTooltipsEnabled.setPropertyModel(
			LambdaModel.of(settings::isTooltipsEnabled, settings::setTooltipsEnabled));
		chkSaveWhenLocking.setPropertyModel(
			LambdaModel.of(settings::isSaveWhenLocking, settings::setSaveWhenLocking));
		chkRememberKeyFiles.setPropertyModel(
			LambdaModel.of(settings::isRememberKeyFiles, settings::setRememberKeyFiles));
		spnAutoLockMinutes.setPropertyModel(
			LambdaModel.of(settings::getAutoLockMinutes, settings::setAutoLockMinutes));
		spnCloseLockedMinutes.setPropertyModel(LambdaModel.of(settings::getCloseLockedAfterMinutes,
			settings::setCloseLockedAfterMinutes));
		spnClipboardClearSeconds.setPropertyModel(
			LambdaModel.of(settings::getClipboardClearSeconds, settings::setClipboardClearSeconds));
	}

	/**
	 * The names of the look and feels this Java runtime has installed
	 *
	 * @return the names of the installed look and feels
	 */
	private static String[] installedLookAndFeelNames()
	{
		return Arrays.stream(UIManager.getInstalledLookAndFeels())
			.map(UIManager.LookAndFeelInfo::getName).toArray(String[]::new);
	}

	/**
	 * The name, as the settings keep it, of the look and feel that is on the screen
	 *
	 * @return the name of the installed look and feel whose class is the active one, or
	 *         {@code null} if the active look and feel is not among the installed ones
	 */
	public static String installedNameOfActiveLookAndFeel()
	{
		LookAndFeel current = UIManager.getLookAndFeel();
		if (current == null)
		{
			return null;
		}
		for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
		{
			if (info.getClassName().equals(current.getClass().getName()))
			{
				return info.getName();
			}
		}
		return null;
	}

	/**
	 * Applies the installed look and feel with the given name to every open window
	 *
	 * @param name
	 *            the look and feel name as reported by {@link UIManager.LookAndFeelInfo#getName()}
	 */
	public static void applyLookAndFeel(String name)
	{
		applyLookAndFeel(name, null);
	}

	/**
	 * Tells whether the installed look and feel of the given name is the one in use, with the given
	 * theme when it is Metal
	 *
	 * @param name
	 *            the name of an installed look and feel
	 * @param metalTheme
	 *            the theme for Metal, or {@code null} for no preference
	 * @return true when a look and feel of that name is installed and in use, false when it is not
	 *         in use or not installed
	 */
	public static boolean isLookAndFeelActive(String name, MetalThemeChoice metalTheme)
	{
		for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
		{
			if (info.getName().equals(name))
			{
				return isActive(info, metalTheme);
			}
		}
		return false;
	}

	private static boolean isActive(UIManager.LookAndFeelInfo info, MetalThemeChoice metalTheme)
	{
		boolean themed = metalTheme != null
			&& MetalLookAndFeel.class.getName().equals(info.getClassName());
		LookAndFeel current = UIManager.getLookAndFeel();
		return current != null && current.getClass().getName().equals(info.getClassName())
			&& (!themed || metalTheme == MetalThemeChoice.ofTheRuntime());
	}

	/**
	 * Applies the installed look and feel of the given name, and for Metal the given theme first
	 * (#1065): Metal and Ocean share one class, so a Metal that is already active is set again when
	 * it draws with another theme than the saved one
	 *
	 * @param name
	 *            the name of an installed look and feel
	 * @param metalTheme
	 *            the theme for Metal, or {@code null} to keep the runtime's
	 */
	public static void applyLookAndFeel(String name, MetalThemeChoice metalTheme)
	{
		for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
		{
			if (info.getName().equals(name))
			{
				boolean themed = metalTheme != null
					&& MetalLookAndFeel.class.getName().equals(info.getClassName());
				if (isActive(info, metalTheme))
				{
					// already the active look and feel - skip the needless updateComponentTreeUI
					// pass (it re-installs every menu's UI and spams KeyboardManager warnings)
					return;
				}
				try
				{
					if (themed)
					{
						metalTheme.install();
					}
					UIManager.setLookAndFeel(info.getClassName());
					updateEveryWindowOnTheEventDispatchThread();
				}
				catch (Exception exception)
				{
					// ignore - an unavailable look and feel is not worth failing the dialog for
				}
				return;
			}
		}
	}

	/**
	 * Turns tooltips on or off for the whole application - a single JDK-wide switch, so this needs
	 * no per-component work in any of the panels that call {@code setToolTipText(...)}
	 *
	 * @param enabled
	 *            whether tooltips are shown
	 */
	public static void applyTooltipsEnabled(boolean enabled)
	{
		ToolTipManager.sharedInstance().setEnabled(enabled);
	}

	/**
	 * Re-installs the look and feel on every open window, always on the event dispatch thread.
	 * <p>
	 * {@code updateComponentTreeUI} takes the AWT tree lock and then asks a text component for its
	 * preferred size, which needs that component's document. Called from another thread while the
	 * event dispatch thread is writing into such a document - the console tool does exactly that
	 * with the output it captures - the two block each other and the application hangs at startup.
	 * The application builds its frame outside the event dispatch thread
	 * ({@code StartMysticCryptApplication}), so this cannot be left to the caller.
	 */
	private static void updateEveryWindowOnTheEventDispatchThread()
	{
		Runnable updateAll = () -> {
			for (Window window : Window.getWindows())
			{
				SwingUtilities.updateComponentTreeUI(window);
			}
		};
		if (SwingUtilities.isEventDispatchThread())
		{
			updateAll.run();
			return;
		}
		try
		{
			SwingUtilities.invokeAndWait(updateAll);
		}
		catch (final InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
		}
		catch (final java.lang.reflect.InvocationTargetException failed)
		{
			// same as above: an unavailable look and feel is not worth failing the caller for
		}
	}
}
