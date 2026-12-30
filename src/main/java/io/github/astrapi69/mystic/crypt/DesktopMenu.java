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
package io.github.astrapi69.mystic.crypt;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.LookAndFeel;
import javax.swing.MenuElement;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import io.github.astrapi69.browser.BrowserControlExtensions;
import io.github.astrapi69.collection.set.SetFactory;
import io.github.astrapi69.component.model.enumeration.visibility.RenderMode;
import io.github.astrapi69.design.pattern.observer.event.EventListener;
import io.github.astrapi69.design.pattern.observer.event.EventObject;
import io.github.astrapi69.design.pattern.observer.event.EventSource;
import io.github.astrapi69.lang.ClassExtensions;
import io.github.astrapi69.mystic.crypt.action.ApplicationToggleFullScreenAction;
import io.github.astrapi69.mystic.crypt.action.CloseApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.EndApplicationAction;
import io.github.astrapi69.mystic.crypt.action.ExportKeePassDatabaseAction;
import io.github.astrapi69.mystic.crypt.action.ImportKeePassDatabaseAction;
import io.github.astrapi69.mystic.crypt.action.LockWorkspaceAction;
import io.github.astrapi69.mystic.crypt.action.NewApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.NewSettingsFrameAction;
import io.github.astrapi69.mystic.crypt.action.OpenDatabaseTreeFrameAction;
import io.github.astrapi69.mystic.crypt.action.OpenExistingDatabaseAction;
import io.github.astrapi69.mystic.crypt.action.OpenPrivateKeyAction;
import io.github.astrapi69.mystic.crypt.action.SaveApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.SaveAsApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.SearchApplicationFileAction;
import io.github.astrapi69.mystic.crypt.app.file.xml.ReadOnlyVault;
import io.github.astrapi69.mystic.crypt.eventbus.ApplicationEventBus;
import io.github.astrapi69.mystic.crypt.lock.PublicAccess;
import io.github.astrapi69.mystic.crypt.menu.PluginMenuOrder;
import io.github.astrapi69.mystic.crypt.panel.info.ApplicationInfo;
import io.github.astrapi69.mystic.crypt.panel.info.ApplicationInfoPanel;
import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.LookAndFeelChoice;
import io.github.astrapi69.mystic.crypt.ui.screen.WindowStateMenu;
import io.github.astrapi69.swing.action.OpenBrowserAction;
import io.github.astrapi69.swing.action.ShowInfoDialogAction;
import io.github.astrapi69.swing.base.BaseDesktopMenu;
import io.github.astrapi69.swing.base.BaseMenuId;
import io.github.astrapi69.swing.menu.KeyStrokeExtensions;
import io.github.astrapi69.swing.menu.MenuExtensions;
import io.github.astrapi69.swing.menu.ParentMenuResolver;
import io.github.astrapi69.swing.menu.model.KeyStrokeInfo;
import io.github.astrapi69.swing.menu.model.MenuItemInfo;
import lombok.NonNull;
import lombok.extern.java.Log;

/**
 * The class {@link DesktopMenu}
 */
@Log
public class DesktopMenu extends BaseDesktopMenu implements EventListener<EventObject<RenderMode>>
{
	/**
	 * Key of the sentence that opens the licence dialog and points to NOTICE.txt and to the folder
	 * legal/third-party, both in the installation directory (#1014).
	 */
	static final String LICENSE_NOTICE_KEY = "dialog.license.notice";

	/** English default of {@link #LICENSE_NOTICE_KEY}, shown when the bundle cannot be read. */
	static final String LICENSE_NOTICE_DEFAULT = "The credits and the license texts of the bundled third-party works are in NOTICE.txt and in the folder legal/third-party, both in the installation directory.";

	/** What the lock entry says while a vault is signed in */
	private static final String LOCK_WORKSPACE_TEXT = Messages.getString(MenuId.LOCK_WORKSPACE_KEY,
		"Lock workspace");

	/**
	 * What the lock entry says while the vault is locked, where pressing it brings the unlock
	 * prompt back (#889)
	 */
	private static final String UNLOCK_WORKSPACE_TEXT = Messages
		.getString("global.menu.file.unlock.workspace", "Unlock workspace...");

	private Map<String, Boolean> enabledMenuIdsWithExistingModel;

	private Map<String, Boolean> enabledMenuIdsWithEmptyModel;

	/**
	 * Instantiates a new desktop menu.
	 */
	public DesktopMenu(@NonNull Component applicationFrame)
	{
		super(applicationFrame);
		// register as listener...
		final EventSource<EventObject<RenderMode>> eventSource = ApplicationEventBus.getSaveState();
		eventSource.add(this);
	}

	/**
	 * The menu bar that is actually showing, not the one this menu was built with.
	 * <p>
	 * The library field this would otherwise return is a snapshot taken once, in the constructor,
	 * and never updated - {@code setJMenuBar(...)} replaces what the frame displays without telling
	 * this class. Deferring to the frame's own, live {@code JMenuBar} is what every caller of
	 * {@link #getMenubar()} in this class actually wants: the bar the user is looking at, whether
	 * or not a persisted layout has swapped it out since this menu was constructed.
	 *
	 * @return the frame's current menu bar, or the constructor's snapshot when the frame has none
	 *         yet or is not a {@link JFrame}
	 */
	@Override
	public JMenuBar getMenubar()
	{
		if (getApplicationFrame()instanceof JFrame frame && frame.getJMenuBar() != null)
		{
			return frame.getJMenuBar();
		}
		return super.getMenubar();
	}

	@Override
	protected JMenu newEditMenu()
	{
		// @formatter:on
		final JMenu editMenu = MenuItemInfo.builder()
			.text(Messages.getString(BaseMenuId.EDIT.propertiesKey()))
			.mnemonic(MenuExtensions.toMnemonic('E')).name(BaseMenuId.EDIT.propertiesKey()).build()
			.toJMenu();

		// note: "Verify checksum" used to be a built-in edit-menu item - it now ships as the
		// internal checksum plugin (plugins/checksum-plugin) and appears under the "Plugins" menu

		// @formatter:off
		return editMenu;
	}

	/**
	 * Creates the file menu.
	 *
	 * @return the j menu
	 */
	@Override
	protected JMenu newFileMenu()
	{
		// @formatter:on
		// File
		final JMenu fileMenu = MenuItemInfo.builder()
			.text(Messages.getString(BaseMenuId.FILE.propertiesKey(), "File"))
			.name(BaseMenuId.FILE.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('F')).build()
			.toJMenu();
		// New Database: the same action as the toolbar button, so both ways behave alike - the file
		// chooser, the question before an existing file is replaced and the refusal while a vault
		// is open all live in the action
		JMenuItem newDatabaseMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.NEW_DATABASE_KEY, "New Database..."))
			.name(MenuId.NEW_DATABASE.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('N'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed N")))
			.actionListener(new NewApplicationFileAction("New Database")).build().toJMenuItem();
		fileMenu.add(newDatabaseMenuItem);

		// Open Database

		// the way INTO a vault: pick a database file and sign in. Separate from the entry below,
		// which only re-shows a vault that is already open - after cancelling the sign-in that one
		// is disabled and there was nothing left but Exit and a restart (#266)
		JMenuItem openDatabaseFileMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.OPEN_DATABASE_FILE_KEY, "Open Database..."))
			.name(MenuId.OPEN_DATABASE_FILE.propertiesKey())
			.mnemonic(MenuExtensions.toMnemonic('O'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed O")))
			.actionListener(new OpenExistingDatabaseAction("Open Database File")).build()
			.toJMenuItem();
		fileMenu.add(openDatabaseFileMenuItem);

		// re-shows the open vault's view. Its text says so since #266 added the entry above; the
		// component name is unchanged, so a persisted menu arrangement still finds it
		JMenuItem openDatabaseMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.OPEN_DATABASE_KEY, "Show Database View"))
			.name(MenuId.OPEN_DATABASE.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('D'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed D")))
			.actionListener(new OpenDatabaseTreeFrameAction("Open Database")).build().toJMenuItem();
		fileMenu.add(openDatabaseMenuItem);

		// Close the open database
		JMenuItem closeDatabaseMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.CLOSE_DATABASE_KEY, "Close Database"))
			.name(MenuId.CLOSE_DATABASE.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('C'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed W")))
			.actionListener(new CloseApplicationFileAction("Close Database")).build().toJMenuItem();
		fileMenu.add(closeDatabaseMenuItem);

		// Search the open database
		JMenuItem searchMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.SEARCH_KEY, "Search..."))
			.name(MenuId.SEARCH.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('F'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed F")))
			.actionListener(new SearchApplicationFileAction("Search")).build().toJMenuItem();
		fileMenu.add(searchMenuItem);

		// Save application file
		JMenuItem saveApplicationFileMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.SAVE_APPLICATION_FILE_KEY, "Save"))
			.name(MenuId.SAVE_APPLICATION_FILE.propertiesKey())
			.mnemonic(MenuExtensions.toMnemonic('S'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed S")))

			.actionListener(new SaveApplicationFileAction("Save")).build().toJMenuItem();
		fileMenu.add(saveApplicationFileMenuItem);

		// Save as a new database file
		JMenuItem saveAsApplicationFileMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.SAVE_AS_APPLICATION_FILE_KEY, "Save As..."))
			.name(MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey())
			.mnemonic(MenuExtensions.toMnemonic('A'))
			.keyStrokeInfo(KeyStrokeInfo
				.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl shift pressed S")))
			.actionListener(new SaveAsApplicationFileAction("Save As")).build().toJMenuItem();
		fileMenu.add(saveAsApplicationFileMenuItem);

		// Separator
		fileMenu.addSeparator();

		// Import from KeePass
		JMenuItem importKeePassMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.IMPORT_KEEPASS_KEY, "Import from KeePass..."))
			.name(MenuId.IMPORT_KEEPASS.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('I'))
			.actionListener(new ImportKeePassDatabaseAction("Import from KeePass")).build()
			.toJMenuItem();
		fileMenu.add(importKeePassMenuItem);

		// Export to KeePass
		JMenuItem exportKeePassMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.EXPORT_KEEPASS_KEY, "Export to KeePass..."))
			.name(MenuId.EXPORT_KEEPASS.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('X'))
			.actionListener(new ExportKeePassDatabaseAction("Export to KeePass")).build()
			.toJMenuItem();
		fileMenu.add(exportKeePassMenuItem);

		// Separator
		fileMenu.addSeparator();

		// Lock workspace (hide content behind a master-password prompt)
		JMenuItem lockWorkspaceMenuItem = MenuItemInfo.builder().text(LOCK_WORKSPACE_TEXT)
			.name(MenuId.LOCK_WORKSPACE.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('L'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed L")))
			.actionListener(new LockWorkspaceAction("Lock workspace")).build().toJMenuItem();
		fileMenu.add(lockWorkspaceMenuItem);

		// @formatter:off
		// Main secret key menu
		// @formatter:on
		final JMenu keyMenu = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.SECRET_KEY_KEY, "Secret key"))
			.name(MenuId.SECRET_KEY.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('K'))
			.build().toJMenu();
		fileMenu.add(keyMenu);
		// @formatter:off
		// @formatter:on
		// note: "New key generation" used to be a built-in item under this Secret key submenu -
		// it now ships as the internal keygen plugin (plugins/keygen-plugin) and appears under the
		// "Plugins" menu
		// Open private key
		JMenuItem openPrivateKeyMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.OPEN_PRIVATE_KEY_KEY, "Open private key"))
			.name(MenuId.OPEN_PRIVATE_KEY.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('P'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("ctrl pressed P")))

			.actionListener(new OpenPrivateKeyAction("Open private key", getApplicationFrame()))
			.build().toJMenuItem();
		keyMenu.add(openPrivateKeyMenuItem);
		// note: obfuscation used to be wired here as two built-in menu items - it now ships as the
		// internal obfuscation plugin (plugins/obfuscation-plugin) and appears under the "Plugins"
		// menu instead

		// note: "Convert *.der-file to *.pem-file" used to be a built-in file-menu item - it now
		// ships as the internal conversion plugin (plugins/conversion-plugin) and appears under
		// the "Plugins" menu

		// Fullscreen
		JMenuItem toggleFullscreenMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(BaseMenuId.TOGGLE_FULLSCREEN.propertiesKey(),
				"Toggle Fullscreen"))
			.name(BaseMenuId.TOGGLE_FULLSCREEN.propertiesKey())
			.mnemonic(MenuExtensions.toMnemonic('T'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("alt pressed F11")))

			.actionListener(new ApplicationToggleFullScreenAction("Fullscreen",
				MysticCryptApplicationFrame.getInstance()))
			.build().toJMenuItem();
		fileMenu.add(toggleFullscreenMenuItem);

		// note: "Console" used to be a built-in file-menu item - it now ships as the internal
		// console plugin (plugins/console-plugin) and appears under the "Plugins" menu

		// Separator
		fileMenu.addSeparator();

		// note: "Create Certificate" now ships as the internal certificate plugin
		// (plugins/certificate-plugin) and appears under the "Plugins" menu

		// Settings (plugins management + general preferences); always available
		JMenuItem settingsMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.SETTINGS_KEY, "Settings..."))
			.name(MenuId.SETTINGS.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('G'))
			.actionListener(new NewSettingsFrameAction("Settings")).build().toJMenuItem();
		fileMenu.add(settingsMenuItem);

		// Exit
		JMenuItem exitMenuItem = MenuItemInfo.builder()
			.text(Messages.getString(BaseMenuId.EXIT.propertiesKey(), "Exit"))
			.name(BaseMenuId.EXIT.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('E'))
			.keyStrokeInfo(
				KeyStrokeInfo.toKeyStrokeInfo(KeyStrokeExtensions.getKeyStroke("alt pressed F4")))
			.actionListener(new EndApplicationAction("Exit")).build().toJMenuItem();
		fileMenu.add(exitMenuItem);
		// @formatter:off
		return fileMenu;
	}

	@Override
	protected String newLabelTextHelp()
	{
		return Messages.getString(BaseMenuId.HELP.propertiesKey(), "Help");
	}

	@Override
	protected String newLabelTextDonate()
	{
		return Messages.getString(BaseMenuId.HELP_DONATE.propertiesKey(), "Donate");
	}

	@Override
	protected String newLabelTextLicence()
	{
		return Messages.getString(BaseMenuId.HELP_LICENSE.propertiesKey(), "Licence");
	}

	@Override
	protected String newLabelTextInfo()
	{
		return Messages.getString(BaseMenuId.HELP_INFO.propertiesKey(), "Info");
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * Overridden to show this application's own {@link ApplicationInfoPanel} in a plain dialog
	 * instead of the library's {@code InfoDialog}/{@code InfoPanel}, whose layout and fixed
	 * four-field content are not overridable - the redesign needed an icon, links, and more than
	 * those four fields
	 */
	@Override
	protected ShowInfoDialogAction newShowInfoDialogAction(final String name, final Frame owner,
		final String title)
	{
		return new ShowInfoDialogAction(name, owner, title)
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected JDialog newJDialog(final Frame owner, final String title)
			{
				return newApplicationInfoDialog(owner, title);
			}
		};
	}

	/**
	 * Builds the Help &gt; Info dialog
	 *
	 * @param owner
	 *            the application frame to center the dialog on
	 * @param title
	 *            the dialog title
	 * @return the dialog, not yet shown
	 */
	protected JDialog newApplicationInfoDialog(final Frame owner, final String title)
	{
		final JDialog dialog = new JDialog(owner, title, true);
		dialog.setName("dlgApplicationInfo");
		final ApplicationInfo info = ApplicationInfo.current(
			Messages.getString("InfoJPanel.application.name.value", "mystic-crypt-ui"),
			Messages.getString("InfoJPanel.copyright.value", "2016 Asterios Raptis").trim(),
			Messages.getString("InfoJPanel.license.information.value",
				"This Software is licensed under the MIT License"));
		final JButton closeButton = new JButton(Messages.getString("InfoJPanel.button.close", "Close"));
		closeButton.addActionListener(event -> dialog.dispose());
		final JPanel buttonRow = new JPanel();
		buttonRow.add(closeButton);
		dialog.getContentPane().setLayout(new BorderLayout());
		dialog.getContentPane().add(new ApplicationInfoPanel(info), BorderLayout.CENTER);
		dialog.getContentPane().add(buttonRow, BorderLayout.SOUTH);
		dialog.pack();
		dialog.setLocationRelativeTo(owner);
		return dialog;
	}

	/** One place someone can donate through, shown as a choice in the Donate menu */
	record DonateTarget(String label, String url)
	{
	}

	/**
	 * Where this project can be donated to. The library's own default was one hardcoded,
	 * dead SourceForge URL unrelated to this project (#113) - donations here go through
	 * several real, currently active accounts instead of a single choice
	 */
	static final List<DonateTarget> DONATE_TARGETS = List.of(
		new DonateTarget("GitHub Sponsors", "https://github.com/sponsors/astrapi69"),
		new DonateTarget("Liberapay", "https://liberapay.com/astrapi69"),
		new DonateTarget("Ko-fi", "https://ko-fi.com/astrapi69"), new DonateTarget("PayPal",
			"https://www.paypal.com/donate/?cmd=_s-xclick&hosted_button_id=MJ7V43GU2H386"));

	/**
	 * {@inheritDoc}
	 * <p>
	 * Overridden to show a choice of donation targets instead of jumping straight to the
	 * library's own hardcoded, dead default (#113)
	 */
	@Override
	protected OpenBrowserAction newOpenBrowserToDonateAction(final String name,
		final Component component)
	{
		return new OpenBrowserAction(name, null)
		{
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent actionEvent)
			{
				final JPopupMenu choices = new JPopupMenu();
				for (DonateTarget target : DONATE_TARGETS)
				{
					final JMenuItem item = new JMenuItem(target.label());
					item.addActionListener(event -> BrowserControlExtensions
						.displayURLonStandardBrowser(component, target.url()));
					choices.add(item);
				}
				// shown on the application frame, not on the clicked menu item: a JMenuItem found
				// and clicked by name (as the e2e tests do, since the menu bar's dropdown is never
				// actually opened) is not always "showing" in the sense JPopupMenu.show(...)
				// requires, where the frame that opened the menu always is
				choices.show(component, 0, 0);
			}

			@Override
			protected void onDisplayURLonStandardBrowser(final String url)
			{
				// unused: actionPerformed is overridden to show the choice of donation targets
				// above instead of opening one fixed URL
			}
		};
	}

	@Override
	protected String onNewLicenseText()
	{
		final StringBuilder license = new StringBuilder();
		// a plain, unqualified resource name is ambiguous across every jar on the classpath - this
		// app's own swing-base-components dependency bundles its own "LICENSE.txt" with an unfilled
		// "${year} ${owner}" template, and classpath order decided which one won (#112); the
		// namespaced path below cannot collide with a dependency's own root-level file
		try (InputStream is = ClassExtensions.getResourceAsStream("legal/license.txt"))
		{
			String thisLine;
			final BufferedReader br = new BufferedReader(new InputStreamReader(is));
			while ((thisLine = br.readLine()) != null)
			{
				license.append(thisLine);
				license.append("\n");
			}
		}
		catch (final IOException e)
		{
			log.log(Level.SEVERE, e.getLocalizedMessage(), e);
		}
		return Messages.getString(LICENSE_NOTICE_KEY, LICENSE_NOTICE_DEFAULT) + "\n\n" + license;
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * Overridden to add FlatLaf's four themes alongside the JDK-bundled ones already there (#116),
	 * and to keep the choice of any item in the settings (#1059)
	 */
	@Override
	protected JMenu newLookAndFeelMenu()
	{
		final JMenu menu = super.newLookAndFeelMenu();
		menu.setText(
			Messages.getString(BaseMenuId.LOOK_AND_FEEL.propertiesKey(), "Look and Feel"));
		menu.addSeparator();
		for (final FlatLafTheme theme : FlatLafTheme.values())
		{
			menu.add(newFlatLafMenuItem(theme));
		}
		for (final Component component : menu.getMenuComponents())
		{
			if (component instanceof JMenuItem item)
			{
				// invoked later: the item's own action switches the look, and which listener of
				// the item runs first is not something to rely on (#1059)
				item.addActionListener(
					event -> SwingUtilities.invokeLater(this::persistActiveLookAndFeel));
			}
		}
		return menu;
	}

	/**
	 * The configuration directory the settings live in
	 *
	 * @return the directory, or {@code null} while there is no application frame to ask
	 */
	protected File configurationDirectory()
	{
		final MysticCryptApplicationFrame frame = MysticCryptApplicationFrame.getInstance();
		return frame == null ? null : frame.getConfigurationDirectory();
	}

	/**
	 * Saves the look and feel a menu item has just switched to, so the next start applies it
	 */
	void persistActiveLookAndFeel()
	{
		final File directory = configurationDirectory();
		if (directory != null)
		{
			LookAndFeelChoice.persistActive(directory);
		}
	}

	/**
	 * One Look and Feel menu item for a FlatLaf theme, greyed out while it is already the active
	 * one - the same self-disabling pattern the JDK-bundled items above already use
	 *
	 * @param theme
	 *            the theme this item switches to
	 * @return the menu item
	 */
	private JMenuItem newFlatLafMenuItem(final FlatLafTheme theme)
	{
		final JMenuItem item = new JMenuItem(theme.getLabel())
		{
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled()
			{
				final LookAndFeel current = UIManager.getLookAndFeel();
				if (current != null && theme.getLookAndFeelClass().equals(current.getClass()))
				{
					return false;
				}
				return super.isEnabled();
			}
		};
		item.setName(theme.menuItemName());
		item.addActionListener(event -> applyFlatLaf(theme));
		return item;
	}

	/**
	 * Switches to the given FlatLaf theme and updates every open window's UI to match
	 *
	 * @param theme
	 *            the theme to switch to
	 */
	private void applyFlatLaf(final FlatLafTheme theme)
	{
		try
		{
			UIManager
				.setLookAndFeel(theme.getLookAndFeelClass().getDeclaredConstructor().newInstance());
			SwingUtilities.updateComponentTreeUI(getApplicationFrame());
		}
		catch (ReflectiveOperationException | UnsupportedLookAndFeelException exception)
		{
			log.log(Level.INFO, "Look and Feel could not be applied: " + theme.getLabel(),
				exception);
		}
	}

	/**
	 * Rearranges the menu bar into a best-practice layout: the top-level "Look and Feel" menu and
	 * the "View Mode" submenu (the app's only Edit item) are moved under a single new top-level
	 * "View" menu, and the now-empty Edit menu is dropped - leaving File | View | ... | Help
	 */
	public void reorganizeMenus()
	{
		JMenuBar menubar = getMenubar();
		JMenu viewMenu = MenuItemInfo.builder().text(Messages.getString(MenuId.VIEW_KEY, "View")).name(MenuId.VIEW.propertiesKey())
			.mnemonic(MenuExtensions.toMnemonic('V')).build().toJMenu();

		// move the top-level Look and Feel menu under View
		JMenu lookAndFeelMenu = getLookAndFeelMenu();
		if (lookAndFeelMenu != null)
		{
			menubar.remove(lookAndFeelMenu);
			viewMenu.add(lookAndFeelMenu);
		}
		// maximize, minimize and restore: the window opens as big as its screen, and without these
		// items it could not be made smaller again
		if (getApplicationFrame()instanceof Frame applicationFrame)
		{
			viewMenu.add(WindowStateMenu.createFor(applicationFrame));
		}
		// drop the now-empty Edit menu and put View where Edit was (right after File)
		int insertIndex = menubar.getMenuCount();
		JMenu editMenu = getEditMenu();
		if (editMenu != null)
		{
			int editIndex = menubar.getComponentIndex(editMenu);
			if (editIndex >= 0)
			{
				insertIndex = editIndex;
				menubar.remove(editMenu);
			}
		}
		menubar.add(viewMenu, insertIndex);
		menubar.revalidate();
		menubar.repaint();
	}

	/**
	 * The menu components of plugins that declared themselves usable without a vault. Rebuilt with
	 * the plugins menu, and by identity rather than by name: a plugin's items need not have one
	 */
	private Set<Component> publicPluginComponents;

	/**
	 * The set, created on first use rather than in a field initializer. The base class calls into
	 * this menu while it is still being constructed, so a subclass field is not assigned yet at
	 * that point - the same reason getEnabledMenuIdsWithEmptyModel() below is lazy
	 *
	 * @return the menu components of plugins that declared themselves usable without a vault
	 */
	private Set<Component> publicPluginComponents()
	{
		if (publicPluginComponents == null)
		{
			publicPluginComponents = java.util.Collections
				.newSetFromMap(new java.util.IdentityHashMap<>());
		}
		return publicPluginComponents;
	}

	/**
	 * The menu components {@link #onEnableByPublic()} switched from enabled to disabled, held until
	 * the next sign-in gives them back. By identity, like {@link #publicPluginComponents()}: a
	 * plugin's items need not have a name
	 */
	private Set<Component> takenByThePublicState;

	/**
	 * The set, created on first use for the same reason as {@link #publicPluginComponents()}
	 *
	 * @return the menu components the state of no vault being open disabled
	 */
	private Set<Component> takenByThePublicState()
	{
		if (takenByThePublicState == null)
		{
			takenByThePublicState = java.util.Collections
				.newSetFromMap(new java.util.IdentityHashMap<>());
		}
		return takenByThePublicState;
	}

	/**
	 * Builds the "Plugins" menu from the given extensions and, if it has at least one item,
	 * appends it to the menu bar
	 *
	 * @param contributions
	 *            the {@link PluginMenuContribution} extensions found by the plugin manager
	 * @param hostWindow
	 *            where the plugins open their windows
	 * @return the created "Plugins" {@link JMenu}, not attached to the menu bar if no items were
	 *         contributed
	 */
	public JMenu addPluginsMenu(@NonNull List<PluginMenuContribution> contributions,
		@NonNull HostWindow hostWindow)
	{
		JMenuBar menubar = getMenubar();
		// a refresh rebuilds every item, so what was collected for the previous set of plugins
		// would keep stale components public
		publicPluginComponents().clear();
		// remove a previously built plugins menu so a refresh replaces it instead of stacking a
		// second "Plugins" menu onto the menu bar
		for (int index = menubar.getMenuCount() - 1; index >= 0; index--)
		{
			JMenu existing = menubar.getMenu(index);
			if (existing != null && MenuId.PLUGINS.propertiesKey().equals(existing.getName()))
			{
				menubar.remove(index);
			}
		}

		JMenu pluginsMenu = MenuItemInfo.builder()
			.text(Messages.getString(MenuId.PLUGINS.propertiesKey(), "Plugins"))
			.name(MenuId.PLUGINS.propertiesKey()).mnemonic(MenuExtensions.toMnemonic('P')).build()
			.toJMenu();

		// alphabetical by name is the fallback every plugin gets by leaving its anchor at the
		// default LAST - not the order the plugin manager happens to hand contributions over in,
		// which follows how the plugin directory is read and changes on every reinstall
		List<PluginMenuContribution> inNameOrder = new java.util.ArrayList<>(contributions);
		inNameOrder.sort(java.util.Comparator.comparing(
			contribution -> contribution.getMenuName() == null ? "" : contribution.getMenuName(),
			String.CASE_INSENSITIVE_ORDER));

		// a plugin's own submenu, keyed by its name so it can be placed once PluginMenuOrder has
		// resolved every submenu's anchor against its siblings
		Map<String, JMenu> submenusByName = new LinkedHashMap<>();
		List<PluginMenuOrder.Entry> orderingEntries = new java.util.ArrayList<>();
		for (PluginMenuContribution contribution : inNameOrder)
		{
			try
			{
				contribution.connect(hostWindow);
				List<JMenuItem> items = contribution.getMenuItems();
				if (items == null || items.isEmpty())
				{
					continue;
				}
				String menuName = contribution.getMenuName();
				if (menuName != null && !menuName.isBlank())
				{
					// group this plugin's items under its own submenu of the "Plugins" menu
					JMenu pluginSubmenu = new JMenu(menuName);
					pluginSubmenu.setName(menuName);
					pluginSubmenu.setIcon(contribution.getMenuIcon());
					items.forEach(pluginSubmenu::add);
					if (contribution.isUsableWithoutAVault())
					{
						publicPluginComponents().add(pluginSubmenu);
						publicPluginComponents().addAll(items);
					}
					submenusByName.put(menuName, pluginSubmenu);
					orderingEntries.add(new PluginMenuOrder.Entry(menuName, contribution.getAnchor(),
						contribution.getRelativeToMenuId()));
				}
				else
				{
					// no submenu name declared: added directly, in today's alphabetical position.
					// There is no stable name here for another plugin to anchor against, or for
					// this one to anchor itself with, so it stays out of anchor ordering entirely
					items.forEach(pluginsMenu::add);
					if (contribution.isUsableWithoutAVault())
					{
						publicPluginComponents().addAll(items);
					}
				}
			}
			catch (RuntimeException runtimeException)
			{
				log.log(Level.WARNING, "Plugin extension " + contribution.getClass().getName()
					+ " failed to provide menu items", runtimeException);
			}
		}
		// FIRST/BEFORE/AFTER move a submenu to its declared place; everything left at the default
		// LAST flows through in the alphabetical order it was fed in above - so a plugin that
		// never sets an anchor keeps exactly today's position
		for (String name : PluginMenuOrder.orderedNames(orderingEntries))
		{
			pluginsMenu.add(submenusByName.get(name));
		}
		if (pluginsMenu.getItemCount() > 0)
		{
			// best practice: the Help menu stays last, so insert the Plugins menu just before it
			JMenu helpMenu = getHelpMenu();
			int helpIndex = helpMenu == null ? -1 : menubar.getComponentIndex(helpMenu);
			if (helpIndex >= 0)
			{
				menubar.add(pluginsMenu, helpIndex);
			}
			else
			{
				menubar.add(pluginsMenu);
			}
		}
		menubar.revalidate();
		menubar.repaint();
		return pluginsMenu;
	}

	/**
	 * Puts the menu into the state that belongs to no vault being open.
	 * <p>
	 * Every entry is asked, and only what is named public stays enabled - the host entries through
	 * {@link PublicAccess#isPublicMenuId(String)}, a plugin's entries because the plugin declared
	 * itself usable without a vault. What this replaced decided the other way round: everything was
	 * enabled except a handful of named entries, so both KeePass entries, "Lock workspace" and every
	 * plugin item ever added were public without anyone deciding so (#232).
	 * <p>
	 * Entries are enabled rather than left alone, so this also puts back what a previous signed-in
	 * state had enabled. The FlatLaf theme items are unaffected by that: their own
	 * {@code isEnabled()} keeps the active theme greyed out whatever is set here.
	 */
	public void onEnableByPublic()
	{
		boolean aVaultIsOpen = MysticCryptApplicationFrame.getInstance().getModelObject()
			.getMasterPwFileModelBean() != null;
		JMenuBar menubar = getMenubar();
		List<MenuElement> allMenuElements = ParentMenuResolver.getAllMenuElements(menubar, true);
		allMenuElements.forEach(menuElement -> {
			Component component = menuElement.getComponent();
			boolean offered = PublicAccess.isOfferedWithoutSignIn(component.getName(),
				aVaultIsOpen, isPublicEntry(component));
			// remembered, so the next sign-in gives back exactly what this took (#1006)
			if (component.isEnabled() && !offered)
			{
				takenByThePublicState().add(component);
			}
			component.setEnabled(offered);
		});
		// locked, the lock entry brings the unlock prompt back, and says so (#889)
		nameTheLockEntry(aVaultIsOpen ? UNLOCK_WORKSPACE_TEXT : LOCK_WORKSPACE_TEXT);

		// the toolbar is the same decision on a second surface, so it asks the same predicate. It
		// used to name what to disable, which meant a button added later was public by default -
		// the defect this whole change is about, in second place (#269)
		ApplicationToolbar toolBar = (ApplicationToolbar)MysticCryptApplicationFrame.getInstance()
			.getToolBar();
		if (toolBar != null)
		{
			toolBar.getToolbarItems()
				.forEach(toolbarItem -> toolbarItem.setEnabled(PublicAccess.isOfferedWithoutSignIn(
					toolbarItem.getName(), aVaultIsOpen,
					PublicAccess.isPublicToolbarId(toolbarItem.getName()))));
		}
	}

	/**
	 * Gives the lock entry the text that says what pressing it does now
	 *
	 * @param text
	 *            the text
	 */
	private void nameTheLockEntry(final String text)
	{
		ParentMenuResolver.getAllMenuElements(getMenubar(), true).stream()
			.map(MenuElement::getComponent)
			.filter(component -> MenuId.LOCK_WORKSPACE_KEY.equals(component.getName()))
			.filter(JMenuItem.class::isInstance).map(JMenuItem.class::cast)
			.forEach(entry -> entry.setText(text));
	}
	
	/**
	 * Puts the menu into the state that belongs to a signed-in vault.
	 * <p>
	 * Everything {@link #onEnableByPublic()} disabled is enabled again first, and only then do the
	 * host entries take the state their map names. Asking the map alone left every entry it does
	 * not name as the signed-out state had set it: the plugin entries that need a vault stayed
	 * disabled after an unlock, after opening a second database and after closing and opening one
	 * again, and only the first sign-in after the start offered them, because the plugins are
	 * loaded after it and their menu is built afresh (#1006).
	 */
	public void onEnableBySignin()
	{
		if (MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn())
		{
			nameTheLockEntry(LOCK_WORKSPACE_TEXT);
			takenByThePublicState().forEach(component -> component.setEnabled(true));
			takenByThePublicState().clear();
			JMenuBar menubar = getMenubar();
			List<MenuElement> allMenuElements = ParentMenuResolver.getAllMenuElements(menubar,
					true);
			allMenuElements.forEach(menuElement -> {
				String name = menuElement.getComponent().getName();
				if (getEnabledMenuIdsWithExistingModel().containsKey(name))
				{
					menuElement.getComponent()
							.setEnabled(enabledMenuIdsWithExistingModel.get(name));
				}
			});
		}
		final Set<String> disabledToolBarMenus = SetFactory.newHashSet(
				MenuId.SAVE_APPLICATION_FILE.propertiesKey(),
				MenuId.SAVE_APPLICATION_FILE_TOOL_BAR.propertiesKey()

		);
		ApplicationToolbar toolBar = (ApplicationToolbar) MysticCryptApplicationFrame.getInstance().getToolBar();
		toolBar.getToolbarItems().forEach(toolbarItem -> toolbarItem
			.setEnabled(!disabledToolBarMenus.contains(toolbarItem.getName())));
		offerSavingOfPendingChanges();
		disableSavingOfAReadOnlyVault();
	}

	/**
	 * Offers Save when the vault comes back with changes that are not saved yet. Signing in through
	 * here leaves Save disabled, which is right for a vault just opened, where nothing has changed;
	 * the unlock signs in through here as well, and a vault locked with unsaved changes keeps them
	 * on purpose (#304), so it has to be able to save them right away rather than after the next
	 * edit (#913)
	 */
	private void offerSavingOfPendingChanges()
	{
		if (MysticCryptApplicationFrame.getInstance().getModelObject().isDirty())
		{
			offerSaving(true);
		}
	}

	/**
	 * Enables or disables the Save entry and the toolbar's Save button, never for a vault this
	 * build may not write (#402)
	 *
	 * @param offered
	 *            whether saving is to be offered
	 */
	private void offerSaving(final boolean offered)
	{
		boolean enabled = offered && !isTheOpenVaultReadOnly();
		ApplicationToolbar toolBar = (ApplicationToolbar)MysticCryptApplicationFrame.getInstance()
			.getToolBar();
		toolBar.getToolbarItems().stream()
			.filter(toolbarItem -> MenuId.SAVE_APPLICATION_FILE_TOOL_BAR.propertiesKey()
				.equals(toolbarItem.getName()))
			.forEach(toolbarItem -> toolbarItem.setEnabled(enabled));
		ParentMenuResolver.getAllMenuElements(getMenubar(), true).stream()
			.map(MenuElement::getComponent)
			.filter(component -> MenuId.SAVE_APPLICATION_FILE.propertiesKey()
				.equals(component.getName()))
			.forEach(component -> component.setEnabled(enabled));
	}

	/**
	 * Keeps Save, Save As and the toolbar's Save disabled while the open vault is in a format this
	 * version reads and does not write ({@link ReadOnlyVault}, #402, #866). The writer refuses such
	 * a write as well; this is the half the user sees
	 */
	private void disableSavingOfAReadOnlyVault()
	{
		if (!isTheOpenVaultReadOnly())
		{
			return;
		}
		Set<String> savingItems = SetFactory.newHashSet(
			MenuId.SAVE_APPLICATION_FILE.propertiesKey(),
			MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey(),
			MenuId.SAVE_APPLICATION_FILE_TOOL_BAR.propertiesKey());
		ParentMenuResolver.getAllMenuElements(getMenubar(), true).stream()
			.map(MenuElement::getComponent)
			.filter(component -> savingItems.contains(component.getName()))
			.forEach(component -> component.setEnabled(false));
		ApplicationToolbar toolBar = (ApplicationToolbar)MysticCryptApplicationFrame.getInstance()
			.getToolBar();
		toolBar.getToolbarItems().stream()
			.filter(toolbarItem -> savingItems.contains(toolbarItem.getName()))
			.forEach(toolbarItem -> toolbarItem.setEnabled(false));
	}

	private static boolean isTheOpenVaultReadOnly()
	{
		return ReadOnlyVault.reasonOf(MysticCryptApplicationFrame.getInstance().getModelObject())
			.isPresent();
	}

	/**
	 * Whether this menu component is offered while no vault is open: a host entry the whitelist
	 * names, or an entry of a plugin that declared itself usable without one. Plugin items are
	 * recognised by identity rather than by name, because a plugin's items need not carry one
	 *
	 * @param component
	 *            the menu component
	 * @return true if it stays enabled without a vault
	 */
	private boolean isPublicEntry(final Component component)
	{
		return PublicAccess.isPublicMenuId(component.getName())
			|| publicPluginComponents().contains(component);
	}

	public Map<String, Boolean> getEnabledMenuIdsWithEmptyModel() {
		if(enabledMenuIdsWithEmptyModel == null) {
			Set<BaseMenuId> disabledBaseMenus = SetFactory.newHashSet(
					BaseMenuId.EDIT,
					BaseMenuId.LOOK_AND_FEEL,
					BaseMenuId.LOOK_AND_FEEL_GTK,
					BaseMenuId.LOOK_AND_FEEL_METAL,
					BaseMenuId.LOOK_AND_FEEL_OCEAN,
					BaseMenuId.LOOK_AND_FEEL_MOTIF,
					BaseMenuId.LOOK_AND_FEEL_NIMBUS,
					BaseMenuId.LOOK_AND_FEEL_SYSTEM,
					BaseMenuId.TOGGLE_FULLSCREEN
			);
			Set<MenuId> disabledMenus = SetFactory.newHashSet(
					MenuId.OPEN_DATABASE,
					MenuId.SAVE_APPLICATION_FILE,
					MenuId.SAVE_AS_APPLICATION_FILE,
					MenuId.SECRET_KEY,
					MenuId.OPEN_PRIVATE_KEY,
					MenuId.SEARCH
			);
			enabledMenuIdsWithEmptyModel = new LinkedHashMap<>();
			Arrays.stream(BaseMenuId.values())
					.forEach(baseMenuId -> {
						if(disabledBaseMenus.contains(baseMenuId)) {
							enabledMenuIdsWithEmptyModel.put(baseMenuId.propertiesKey(), false);
						} else {
							enabledMenuIdsWithEmptyModel.put(baseMenuId.propertiesKey(), true);
						}
					});
			Arrays.stream(MenuId.values())
					.forEach(menuId -> {
						if(disabledMenus.contains(menuId)) {
							enabledMenuIdsWithEmptyModel.put(menuId.propertiesKey(), false);
						} else {
							enabledMenuIdsWithEmptyModel.put(menuId.propertiesKey(), true);
						}
					});
		}
		return enabledMenuIdsWithEmptyModel;
	}

	public Map<String, Boolean> getEnabledMenuIdsWithExistingModel() {
		if(enabledMenuIdsWithExistingModel == null) {

			Set<MenuId> disabledMenus = SetFactory.newHashSet(
					MenuId.SAVE_APPLICATION_FILE
			);
			final Map<String, Boolean> menuIds = new LinkedHashMap<>();
			Arrays.stream(BaseMenuId.values())
					.forEach(baseMenuId -> menuIds.put(baseMenuId.propertiesKey(), true));
			MenuId[] values = MenuId.values();
			Arrays.stream(values)
					.forEach(menuId -> {
						if(disabledMenus.contains(menuId)) {
							menuIds.put(menuId.propertiesKey(), false);
						} else {
							menuIds.put(menuId.propertiesKey(), true);
						}
					});
			enabledMenuIdsWithExistingModel = menuIds;
		}
		return enabledMenuIdsWithExistingModel;
	}


	@Override
	public void onEvent(EventObject<RenderMode> event)
	{
		offerSaving(RenderMode.EDITABLE.equals(event.getSource()));
	}
}
