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

import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Path;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;

import javax.swing.*;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.pf4j.PluginManager;
import org.pf4j.PluginWrapper;

import io.github.astrapi69.awt.extension.ClipboardExtensions;
import io.github.astrapi69.component.model.enumeration.visibility.RenderMode;
import io.github.astrapi69.design.pattern.observer.event.EventObject;
import io.github.astrapi69.file.create.DirectoryFactory;
import io.github.astrapi69.icon.ImageIconFactory;
import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.action.LockWorkspaceAction;
import io.github.astrapi69.mystic.crypt.action.NewApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.OpenDatabaseTreeFrameAction;
import io.github.astrapi69.mystic.crypt.action.SaveApplicationFileAction;
import io.github.astrapi69.mystic.crypt.action.SaveBeforeCloseConfirmation;
import io.github.astrapi69.mystic.crypt.app.file.JsonFileStore;
import io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices;
import io.github.astrapi69.mystic.crypt.app.file.xml.ReadOnlyVault;
import io.github.astrapi69.mystic.crypt.clipboard.ClipboardClearWatchdog;
import io.github.astrapi69.mystic.crypt.eventbus.ApplicationEventBus;
import io.github.astrapi69.mystic.crypt.lock.IdleLockDecision;
import io.github.astrapi69.mystic.crypt.lock.IdleLockWatchdog;
import io.github.astrapi69.mystic.crypt.lock.LockableWorkspace;
import io.github.astrapi69.mystic.crypt.lock.OpenEditors;
import io.github.astrapi69.mystic.crypt.lock.WorkspaceLockDecision;
import io.github.astrapi69.mystic.crypt.menu.MenuLayoutSupport;
import io.github.astrapi69.mystic.crypt.panel.dbtree.EntryActions;
import io.github.astrapi69.mystic.crypt.panel.search.SearchToolbarPanel;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileDialog;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MemoizedSigninModelBean;
import io.github.astrapi69.mystic.crypt.plugin.PluginArchives;
import io.github.astrapi69.mystic.crypt.plugin.PluginNotices;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.VerifiedPluginManager;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryActionContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSignerContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNoticeContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCryptContribution;
import io.github.astrapi69.mystic.crypt.plugin.vault.ModelVaultState;
import io.github.astrapi69.mystic.crypt.plugin.vault.PluginVaultConnections;
import io.github.astrapi69.mystic.crypt.plugin.vault.SignedInKeyCrypt;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.GeneralSettingsPanel;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;
import io.github.astrapi69.mystic.crypt.settings.PluginStartNotice;
import io.github.astrapi69.mystic.crypt.signing.KeyMaintenanceForPlugins;
import io.github.astrapi69.mystic.crypt.signing.SignerForPlugins;
import io.github.astrapi69.mystic.crypt.ui.icon.ApplicationIcon;
import io.github.astrapi69.mystic.crypt.ui.screen.HostDialogs;
import io.github.astrapi69.mystic.crypt.ui.screen.NoticeStrip;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.ui.screen.SwingUserActivity;
import io.github.astrapi69.mystic.crypt.ui.screen.ToolWindowFit;
import io.github.astrapi69.mystic.crypt.ui.screen.WindowsBehindTheLock;
import io.github.astrapi69.mystic.crypt.vault.NodeNumbers;
import io.github.astrapi69.mystic.crypt.vault.VaultCloseSupport;
import io.github.astrapi69.swing.base.ApplicationPanelFrame;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.button.builder.JButtonInfo;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.model.component.JMTextField;
import io.github.astrapi69.swing.panel.desktoppane.JDesktopPanePanel;
import io.github.astrapi69.swing.plaf.LookAndFeels;
import io.github.astrapi69.swing.splashscreen.ProgressBarSplashScreen;
import io.github.astrapi69.swing.splashscreen.SplashScreenModelBean;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NonNull;
import lombok.experimental.FieldDefaults;
import lombok.extern.java.Log;

/**
 * The class {@link MysticCryptApplicationFrame}
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@Log
public class MysticCryptApplicationFrame extends ApplicationPanelFrame<ApplicationModelBean>
{
	public static final String MEMOIZED_SIGNIN_JSON_FILENAME = "memoizedSignin.json";
	public static final String APPLICATION_NAME = "mystic-crypt-ui";

	/** The Constant serialVersionUID. */
	@Serial
	private static final long serialVersionUID = 1L;

	/**
	 * The instance.
	 */
	private static MysticCryptApplicationFrame instance;

	static
	{
		// registers FlatLaf's four themes with UIManager, before the settings dropdown is built
		// and before onAfterInitialize() replays a persisted look-and-feel choice - both look
		// FlatLaf up by name through UIManager.getInstalledLookAndFeels() (#125)
		FlatLafTheme.installAll();
	}

	/**
	 * The {@link BouncyCastleProvider} object
	 */
	BouncyCastleProvider bouncyCastleProvider;

	LongIdGenerator idGenerator;
	JDesktopPanePanel<ApplicationModelBean> desktopPanePanel;

	ApplicationPanel applicationPanel;

	FrameMode frameMode;

	PluginManager pluginManager;

	/**
	 * What the check at the start made of the plugins directory, for the notice about it; null when
	 * the check failed. No initial value here: the super constructor sets it, and an initializer
	 * would run after that
	 */
	private transient PluginStartReport pluginStartReport;

	/** What the plugins say without being asked, and what of it the user dismissed (#642) */
	private transient PluginNotices pluginNotices;

	/** The strip at the lower edge of this window that shows it */
	private NoticeStrip noticeStrip;

	/** The plugins that keep entries in the vault, each bound to its own marker (#675) */
	PluginVaultConnections pluginVaultConnections;

	/** Locks the workspace when the user has been away long enough (#241) */
	transient IdleLockWatchdog idleLockWatchdog;

	/** Clears a copied password or user name off the clipboard again after a while (#352) */
	transient ClipboardClearWatchdog clipboardClearWatchdog;

	/**
	 * initial block
	 */
	{
		bouncyCastleProvider = new BouncyCastleProvider();
	}

	/**
	 * Instantiates a new {@link MysticCryptApplicationFrame}
	 */
	public MysticCryptApplicationFrame()
	{
		super(Messages.getString("mainframe.title"));
		showSplashScreen();
	}

	/**
	 * Gets the single instance of {@link MysticCryptApplicationFrame} object
	 *
	 * @return single instance of {@link MysticCryptApplicationFrame} object
	 */
	public static MysticCryptApplicationFrame getInstance()
	{
		return instance;
	}

	/**
	 * The one generator that numbers the nodes added to the open vault, whichever way they are
	 * added
	 *
	 * @return the generator
	 */
	public LongIdGenerator getIdGenerator()
	{
		if (this.idGenerator == null)
		{
			this.idGenerator = NodeNumbers.generatorFor(getModelObject());
		}
		return this.idGenerator;
	}

	/**
	 * The screen the sign-in dialog was shown on, which is the screen this window opens on. Null
	 * until the dialog has been shown.
	 */
	private transient java.awt.GraphicsConfiguration signinScreen;

	public void showMasterPwDialog()
	{
		File configurationDirectory = getConfigurationDirectory();
		File memoizedSigninFile = new File(configurationDirectory, MEMOIZED_SIGNIN_JSON_FILENAME);
		// a remembered sign-in that cannot be read is no reason to stop the start: the dialog opens
		// empty, and the save after the sign-in keeps the old file aside (#1082)
		final MemoizedSigninModelBean memoizedSigninModelBean = JsonFileStore
			.read(memoizedSigninFile, MemoizedSigninModelBean.class)
			.orElseGet(() -> MemoizedSigninModelBean.builder().build());
		MasterPwFileModelBean masterPwFileModelBean = MasterPwFileModelBean.builder()
			.minPasswordLength(6).withKeyFile(false).withMasterPw(false).showMasterPw(false)
			.build();
		masterPwFileModelBean.merge(memoizedSigninModelBean);
		IModel<MasterPwFileModelBean> model = BaseModel.of(masterPwFileModelBean);
		// the persisted choice, not a hardcoded Nimbus - onAfterInitialize() applied it after the
		// sign-in dialog had already been shown and dismissed, so it never actually reached this
		// dialog (#192); configurationDirectory is already resolved above for the memoized sign-in
		// file, so nothing here waits on main-frame initialization to know the choice
		MysticCryptSettings persistedSettings = MysticCryptSettings.load(configurationDirectory);
		EventThreadTask.runAndWait(() -> showSignInDialog(model, persistedSettings));
	}

	/**
	 * Applies the persisted look and feel, then builds and shows the modal sign-in dialog, and
	 * returns when the dialog is closed. Runs on the event dispatch thread (#1072): Swing
	 * components are created and used there, and a look switch beside another thread's component
	 * construction killed a start with {@code ClassCastException: FlatLightLaf cannot be cast to
	 * NimbusLookAndFeel}. The look comes first so that no component of the dialog is built under
	 * the old one.
	 */
	private void showSignInDialog(final IModel<MasterPwFileModelBean> model,
		final MysticCryptSettings persistedSettings)
	{
		GeneralSettingsPanel.applyLookAndFeel(persistedSettings.getLookAndFeel(),
			persistedSettings.getMetalTheme());
		MasterPwFileDialog dialog = new MasterPwFileDialog(this, MasterPwFileDialog.dialogTitle(),
			true, model);
		dialog.sizeAndCentre(920, 380);
		dialog.addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowOpened(final WindowEvent event)
			{
				StartupSignal.signInDialogShown();
			}
		});
		dialog.setVisible(true);
		signinScreen = dialog.getGraphicsConfiguration();
	}

	protected void showSplashScreen()
	{
		if (getModelObject().isShowSplash())
		{
			SplashScreenModelBean splashScreenModelBean = SplashScreenModelBean.builder()
				.imagePath(getIconPath())
				.text(Messages.getString("mainframe.project.name",
					MysticCryptApplicationFrame.APPLICATION_NAME))
				.min(0).max(100).showTime(1200).showing(true).build();
			IModel<SplashScreenModelBean> modelBeanModel = BaseModel.of(splashScreenModelBean);
			Thread splashScreenThread = new Thread(() -> {
				new ProgressBarSplashScreen(MysticCryptApplicationFrame.this, modelBeanModel)
				{
					@Override
					protected void onBeforeInitialize()
					{
						super.onBeforeInitialize();
						MysticCryptApplicationFrame.this.setVisible(false);
					}
				};
			});
			splashScreenThread.start();
		}
	}

	/**
	 * The image the splash screen shows: the application icon at its largest size (#815)
	 *
	 * @return the class path resource of the 256 px icon
	 */
	protected String getIconPath()
	{
		return ApplicationIcon.LARGEST;
	}

	@Override
	protected void onBeforeInitialize()
	{
		StartupSignal.startBegun();
		// before the sign-in dialog, the first window, opens: it and every other dialog this frame
		// owns show the frame's icon, and the frame had none yet at that time (#815)
		ApplicationIcon.install();
		setIconImages(ApplicationIcon.images());
		if (instance == null)
		{
			instance = this;
		}
		// add once the default provider to the Security class
		setSecurityProvider();
		// initialize model and model object
		ApplicationModelBean applicationModelBean = ApplicationModelBean.builder().build();
		setModel(BaseModel.of(applicationModelBean));
		// sets the configuration directory that the plugins directory is nested under
		super.onBeforeInitialize();
		File pluginsDirectory = DirectoryFactory.newDirectory(getConfigurationDirectory(),
			"plugins");
		pluginManager = VerifiedPluginManager.ofThisApplication(pluginsDirectory.toPath());
	}

	/**
	 * Checks every plugin zip by its signature before anything is unpacked, then unpacks again
	 * every zip that passes whose content is not what its directory holds, before pf4j loads the
	 * plugins (#998, #1093). A zip that does not pass is not loaded and is named in Settings >
	 * Plugins; a failure is reported and nothing else loads
	 */
	private void unpackChangedPluginArchives()
	{
		Path pluginsDirectory = pluginManager.getPluginsRoots().getFirst();
		try
		{
			if (pluginManager instanceof VerifiedPluginManager verified)
			{
				PluginStartReport report = verified.checkBeforeLoading();
				report.refusedZips().forEach(refused -> log.warning(refused.zip()
					+ " is not loaded: " + refused.reason() + " " + refused.detail()));
				pluginStartReport = report;
				return;
			}
			PluginArchives.unpackChanged(pluginsDirectory);
		}
		catch (IOException exception)
		{
			log.log(Level.WARNING, "could not check and unpack the plugin zips in "
				+ pluginsDirectory + " by their content: " + exception.getMessage(), exception);
		}
	}

	private void setSecurityProvider()
	{
		// add once the default provider to the Security class
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			if (getBouncyCastleProvider() == null)
			{
				bouncyCastleProvider = new BouncyCastleProvider();
			}
			Security.addProvider(bouncyCastleProvider);
		}
	}

	@Override
	protected void onBeforeInitializeComponents()
	{
		// show login screen dialog ...
		showMasterPwDialog();
		super.onBeforeInitializeComponents();
	}

	@Override
	protected File newConfigurationDirectory(final @NonNull String parent,
		final @NonNull String child)
	{
		return DirectoryFactory.newDirectory(super.newConfigurationDirectory(parent, child),
			getApplicationName());
	}

	@Override
	protected String newApplicationName()
	{
		return Messages.getString("mainframe.project.name",
			MysticCryptApplicationFrame.APPLICATION_NAME);
	}

	@Override
	protected JMenu newDesktopMenu(@NonNull Component applicationFrame)
	{
		return new DesktopMenu(applicationFrame);
	}

	/**
	 * The image the base class loads and sets as this window's only icon;
	 * {@link #onInitializeComponents()} puts every size back right after
	 *
	 * @return the class path resource of the 256 px icon
	 */
	@Override
	protected String newIconPath()
	{
		return ApplicationIcon.LARGEST;
	}

	/**
	 * Builds the toolbar, the menu and the desktop on the event dispatch thread, where Swing
	 * components are created and used; the start thread that constructs this window waits for it.
	 * Then sets the application icon in every size again after the base class set the one image of
	 * {@link #newIconPath()}, so the system picks the size it needs instead of scaling one (#815)
	 */
	@Override
	protected void onInitializeComponents()
	{
		EventThreadTask.runAndWait(() -> {
			super.onInitializeComponents();
			setIconImages(ApplicationIcon.images());
			// not in the declarations: the base class calls this from its constructor, before a
			// field of this class is initialized
			pluginNotices = new PluginNotices();
			noticeStrip = new NoticeStrip(pluginNotices::dismiss);
			getContentPane().add(noticeStrip, BorderLayout.PAGE_END);
		});
	}

	/**
	 * Loads the plugins on the thread that constructs this window, and does everything that builds
	 * or changes components before and after it on the event dispatch thread
	 */
	@Override
	protected void onAfterInitialize()
	{
		super.onAfterInitialize();
		EventThreadTask.runAndWait(this::arrangeTheOwnMenus);
		// start and load all plugins of application
		unpackChangedPluginArchives();
		pluginManager.loadPlugins();
		pluginManager.startPlugins();
		connectVaultPlugins();
		List<PluginMenuContribution> pluginMenus = pluginManager
			.getExtensions(PluginMenuContribution.class);
		MysticCryptSettings persistedSettings = MysticCryptSettings
			.load(getConfigurationDirectory());
		EventThreadTask.runAndWait(() -> completeTheWindow(pluginMenus, persistedSettings));
		startTheIdleLockWatchdog();
		startTheClipboardClearWatchdog();
		UnreadableFileNotices.listen(this::tell);
		tellAboutRefusedPlugins();
		StartupSignal.startCompleted();
	}

	/**
	 * Puts the menus this application brings itself into their places. The best-practice menu
	 * layout: move Look and Feel under a "View" menu and drop the empty Edit menu. The view MODE is
	 * not a menu entry - it is a combo box in the settings dialog (GeneralSettingsPanel), which
	 * this comment claimed otherwise until #232 went looking for menu entries that do not exist
	 */
	private void arrangeTheOwnMenus()
	{
		desktopPanePanel = (JDesktopPanePanel<ApplicationModelBean>)getMainComponent();
		frameMode = FrameMode.DESKTOP_PANE;
		((DesktopMenu)getMenu()).reorganizeMenus();
	}

	/**
	 * Adds what the loaded plugins and the persisted settings bring to the window, puts it on the
	 * screen of the sign-in dialog and shows the vault, or the menus of the public state when
	 * nobody signed in
	 *
	 * @param pluginMenus
	 *            the menu entries of the started plugins
	 * @param persistedSettings
	 *            the settings as they are on the disk
	 */
	private void completeTheWindow(final List<PluginMenuContribution> pluginMenus,
		final MysticCryptSettings persistedSettings)
	{
		((DesktopMenu)getMenu()).addPluginsMenu(pluginMenus, new MainWindowForPlugins(this));
		// a user defined menu layout, if there is one, wins over the programmatic menu - applied
		// last so it can also rearrange the contributed plugin items
		applyPersistedMenuLayout();
		setTitle(Messages.getString("mainframe.title"));
		// the sign-in dialog applied the persisted look before the components of this window were
		// built, so it is normally in use already; a switch now only re-installs the UI of the
		// finished menus and makes the JDK's keyboard manager write 14 stack traces (#1245). Only
		// a persisted look that could not be applied then falls back to Nimbus and tries again
		if (!GeneralSettingsPanel.isLookAndFeelActive(persistedSettings.getLookAndFeel(),
			persistedSettings.getMetalTheme()))
		{
			// on the event thread, as all of this method: re-installing the UI of every component
			// takes the AWT tree lock, and from the start thread it blocked against the event
			// thread writing a text document (#1097)
			setDefaultLookAndFeel(LookAndFeels.NIMBUS, this);
			// apply a persisted look-and-feel choice on top of the Nimbus default
			GeneralSettingsPanel.applyLookAndFeel(persistedSettings.getLookAndFeel(),
				persistedSettings.getMetalTheme());
		}
		// same for a persisted "no tooltips" preference (#170)
		GeneralSettingsPanel.applyTooltipsEnabled(persistedSettings.isTooltipsEnabled());
		// the sign-in dialog has already been on screen at this point, and the screen it was on is
		// the one the user is sitting in front of - filling the first screen instead is how the
		// application used to open somewhere else entirely on a desk with two monitors
		ScreenPlacement.openMaximized(this, signinScreen);
		onEnableMenu();
		onWindowClosing();
	}

	/**
	 * Tells the user what a notice about a file that could not be read says, with this window as
	 * the message's parent
	 *
	 * @param notice
	 *            the notice
	 */
	private void tell(final UnreadableFileNotices.Notice notice)
	{
		switch (notice)
		{
			case UnreadableFileNotices.SetAside setAside -> tellAboutAFileKeptAside(setAside);
			case UnreadableFileNotices.KeyFilesNotRemembered notRemembered ->
				tellThatKeyFilesAreNotRemembered(notRemembered);
		}
	}

	/**
	 * Tells the user which plugins the check at the start refused (#1093), so that a menu that is
	 * missing is not a silent loss: each refused zip once, and again when it changed. Settings >
	 * Plugins keeps the full list with each reason
	 */
	private void tellAboutRefusedPlugins()
	{
		if (pluginStartReport == null)
		{
			return;
		}
		SwingUtilities.invokeLater(() -> PluginStartNotice.tell(pluginStartReport,
			getConfigurationDirectory(), text -> HostDialogs.tellAndAwaitTheUser(this, text,
				PluginStartNotice.title(), JOptionPane.WARNING_MESSAGE)));
	}

	/**
	 * Tells the user that the settings file could not be read, so key files are not remembered
	 * until it can be (#997)
	 *
	 * @param notRemembered
	 *            the settings file that could not be read
	 */
	private void tellThatKeyFilesAreNotRemembered(
		final UnreadableFileNotices.KeyFilesNotRemembered notRemembered)
	{
		SwingUtilities.invokeLater(() -> OwnedDialogs.tell(this, String.format(Messages.getString(
			"dialog.key.files.not.remembered.message",
			"The settings file %1$s could not be read, so key files are not remembered: the setting "
				+ "in it may be off. Saving the settings writes the file anew."),
			notRemembered.settingsFile().getAbsolutePath()),
			Messages.getString("dialog.key.files.not.remembered.title",
				"Key files are not remembered"),
			JOptionPane.WARNING_MESSAGE));
	}

	/**
	 * Tells the user that a file the application keeps could not be read and was kept aside before
	 * it was written anew (#1082), with this window as the message's parent
	 *
	 * @param setAside
	 *            the file and where it lies now
	 */
	private void tellAboutAFileKeptAside(final UnreadableFileNotices.SetAside setAside)
	{
		SwingUtilities.invokeLater(() -> OwnedDialogs.tell(this, String.format(Messages.getString(
			"dialog.file.kept.aside.message",
			"The file %1$s could not be read, so the application went on with its defaults. Before "
				+ "writing it anew, it kept the old file beside it as %2$s, so nothing in it is lost."),
			setAside.original().getAbsolutePath(), setAside.keptAs().getName()),
			Messages.getString("dialog.file.kept.aside.title", "A file could not be read"),
			JOptionPane.WARNING_MESSAGE));
	}

	/**
	 * Starts watching for a user who walked away (#241).
	 * <p>
	 * The timeout is read from the settings on every check rather than captured here, so changing
	 * it in the settings dialog takes effect at once instead of after a restart. Zero turns it off,
	 * and it is honoured at the deciding end ({@link IdleLockDecision}) rather than only by the
	 * dialog not offering it.
	 */
	private void startTheIdleLockWatchdog()
	{
		idleLockWatchdog = new IdleLockWatchdog(asLockableWorkspace(),
			() -> MysticCryptSettings.load(getConfigurationDirectory()).getAutoLockMinutes(),
			() -> MysticCryptSettings.load(getConfigurationDirectory())
				.getCloseLockedAfterMinutes());
		idleLockWatchdog.start(new SwingUserActivity());
	}

	/**
	 * Starts watching for a copied secret to clear off the clipboard again (#352).
	 * <p>
	 * The interval is read from the settings on every check, the same as the two lock timeouts
	 * above, so changing it in the settings dialog takes effect at once. Arming - remembering what
	 * was actually copied - is the caller's job at the moment of copying; this only starts the
	 * clock that eventually asks whether to clear it.
	 */
	private void startTheClipboardClearWatchdog()
	{
		clipboardClearWatchdog = new ClipboardClearWatchdog(
			() -> MysticCryptSettings.load(getConfigurationDirectory()).getClipboardClearSeconds());
		clipboardClearWatchdog.start();
	}

	/**
	 * This frame as the watchdog sees it: three questions about the workspace and the two things it
	 * may do to it. Written here rather than implemented by the frame, so the watchdog's view stays
	 * the small one it needs instead of the whole application window.
	 * <p>
	 * Public because it is the seam an end-to-end test needs: a watchdog built over this workspace
	 * and a clock the test controls measures the real close against the real frame, without
	 * spending the configured minutes waiting for it
	 *
	 * @return the adapter over this frame
	 */
	public LockableWorkspace asLockableWorkspace()
	{
		return new LockableWorkspace()
		{
			@Override
			public boolean isSignedIn()
			{
				return getModelObject().isSignedIn();
			}

			@Override
			public boolean aVaultIsOpen()
			{
				return VaultCloseSupport.aVaultIsOpen(getModelObject());
			}

			@Override
			public boolean hasUnsavedChanges()
			{
				// an open editor holds what the user typed, the flag holds what the model
				// committed. Both are the user's work, and only the flag was being asked (#303)
				return getModelObject().isDirty() || OpenEditors.anyOpen();
			}

			@Override
			public void lock()
			{
				new LockWorkspaceAction("Lock workspace").actionPerformed(
					new java.awt.event.ActionEvent(MysticCryptApplicationFrame.this, 0, ""));
			}

			@Override
			public void closeVault()
			{
				// the unlock prompt belongs to the vault that is going away, and a prompt left
				// standing would ask for the master password of a database nobody has open (#242)
				LockWorkspaceAction.dismissUnlockPrompt();
				closeOpenVault();
			}
		};
	}

	/**
	 * Replaces the menu bar with the one described by the persisted menu layout, when the
	 * configuration directory holds one. Without a layout file, or when it cannot be applied, the
	 * programmatically built menu stays in place
	 */
	public void applyPersistedMenuLayout()
	{
		JMenuBar currentMenuBar = currentMenuBar();
		JMenuBar menuBar = MenuLayoutSupport.applyPersistedLayout(currentMenuBar,
			getConfigurationDirectory());
		if (menuBar != currentMenuBar)
		{
			setJMenuBar(menuBar);
			menuBar.revalidate();
			menuBar.repaint();
		}
	}

	/**
	 * Exports the menu bar that is currently in place as menu xml
	 *
	 * @return the current menu as xml
	 */
	public String exportCurrentMenuXml()
	{
		return MenuLayoutSupport.exportXml(currentMenuBar());
	}

	/**
	 * Replaces the menu bar with the one described by the given menu xml. Every item keeps the
	 * action it currently has; items with an unknown action id are built but disabled
	 *
	 * @param xml
	 *            the menu xml describing the wanted layout
	 */
	public void applyMenuXml(final @NonNull String xml)
	{
		JMenuBar menuBar = MenuLayoutSupport.build(xml, currentMenuBar());
		setJMenuBar(menuBar);
		menuBar.revalidate();
		menuBar.repaint();
	}

	/**
	 * Saves the given menu xml as the layout that is applied on the next start
	 *
	 * @param xml
	 *            the menu xml
	 * @return the file the layout was written to
	 * @throws java.io.IOException
	 *             if writing fails
	 */
	public java.nio.file.Path saveMenuLayout(final @NonNull String xml) throws java.io.IOException
	{
		return MenuLayoutSupport.save(xml, getConfigurationDirectory());
	}

	/**
	 * Removes a persisted menu layout, so the next start builds the standard menu again
	 *
	 * @return true if a layout file was removed
	 * @throws java.io.IOException
	 *             if deleting fails
	 */
	public boolean resetMenuLayout() throws java.io.IOException
	{
		return java.nio.file.Files
			.deleteIfExists(MenuLayoutSupport.layoutFile(getConfigurationDirectory()));
	}

	private JMenuBar currentMenuBar()
	{
		JMenuBar menuBar = getJMenuBar();
		return menuBar != null ? menuBar : ((DesktopMenu)getMenu()).getMenubar();
	}

	/**
	 * Rebuilds the "Plugins" menu from the currently resolved plugin contributions - call after
	 * enabling, disabling or installing plugins so the menu reflects the change
	 */
	public void refreshPluginsMenu()
	{
		((DesktopMenu)getMenu()).addPluginsMenu(
			pluginManager.getExtensions(PluginMenuContribution.class),
			new MainWindowForPlugins(this));
		// a persisted arrangement of the plugin entries applies here too - enabling or installing a
		// plugin rebuilds the "Plugins" menu from scratch, and without this the rebuilt menu falls
		// back to the alphabetical default and silently drops what the user had arranged
		applyPersistedMenuLayout();
	}

	public void onEnableMenu()
	{
		DesktopMenu menu = (DesktopMenu)getMenu();
		if (getModelObject().isSignedIn())
		{
			menu.onEnableBySignin();
			tellThatAReadOnlyVaultIsOpen();
			applicationPanel = new ApplicationPanel(getModel());
			FrameMode remembered = MysticCryptSettings.load(getConfigurationDirectory())
				.getViewMode();
			// an empty desktop with the database nowhere in sight is not what someone who chose
			// that view asked for - switchToDesktopPane() itself now takes care of that (#132)
			applyViewMode(remembered);
			showTheNoticesOfThePlugins();
		}
		else
		{
			menu.onEnableByPublic();
		}
	}

	@Override
	protected JToolBar newJToolBar()
	{
		ApplicationToolbar toolBar = new ApplicationToolbar();
		toolBar.setSize(this.getWidth(), 25);

		toolBar.add(JButtonInfo.builder()
			.icon(
				ImageIconFactory.newImageIcon("io/github/astrapi69/silk/icons/application_add.png"))
			.toolTipText(Messages.getString("global.toolbar.tooltip.new.database", "New Database"))
			.actionListener(new NewApplicationFileAction("New Database"))
			.name(MenuId.NEW_DATABASE_TOOL_BAR.propertiesKey()).build().toJButton());

		toolBar.add(JButtonInfo.builder()
			.icon(ImageIconFactory.newImageIcon("io/github/astrapi69/silk/icons/disk.png"))
			.toolTipText(Messages.getString("global.toolbar.tooltip.save", "Save"))
			.actionListener(new SaveApplicationFileAction("Save"))
			.name(MenuId.SAVE_APPLICATION_FILE_TOOL_BAR.propertiesKey()).build().toJButton());
		SearchToolbarPanel searchPanel = new SearchToolbarPanel();
		JMTextField searchField = searchPanel.getTxtToolbarSearch();
		// named with the toolbar search id so the menu's enable walks switch it with the rest;
		// disabled until those walks run, because there is nothing to search before signing in.
		// The panel goes onto the toolbar, the field goes into the registry the walks read - a
		// disabled panel would not disable the field inside it.
		searchField.setName(MenuId.SEARCH_TOOL_BAR.propertiesKey());
		searchField.setEnabled(false);
		toolBar.add(searchPanel);
		toolBar.getToolbarItems().add(searchField);
		// JButton lockWorkspace = JButtonInfo.builder()
		// .icon(ImageIconFactory.newImageIcon("io/github/astrapi69/silk/icons/lock.png"))
		// .toolTipText("Lock workspace").actionListener(new LockWorkspaceAction("Lock workspace"))
		// .name(MenuId.LOCK_WORKSPACE_TOOL_BAR.propertiesKey()).build().toJButton();
		// lockWorkspace.setEnabled(false);
		// toolBar.add(lockWorkspace);

		return toolBar;
	}

	@Override
	protected BasePanel<ApplicationModelBean> newMainComponent()
	{
		JDesktopPanePanel<ApplicationModelBean> desktopPanePanel = new JDesktopPanePanel<>();
		ToolWindowFit.installOn(desktopPanePanel.getDesktopPane(),
			OpenDatabaseTreeFrameAction::isDatabaseTreeFrame);
		return desktopPanePanel;
	}

	/**
	 * Puts this frame into the given view.
	 * <p>
	 * Switching to the panel view before signing in is refused rather than attempted: the
	 * application panel only exists once a database is open, and the library refuses a null main
	 * component. The plugins keep calling {@link #switchToDesktopPane()} directly for the window
	 * they are about to open - that is a temporary move and must not become the remembered view.
	 *
	 * @param viewMode
	 *            the view to put the frame into; null is the panel view
	 */
	public void applyViewMode(final FrameMode viewMode)
	{
		if (FrameMode.DESKTOP_PANE.equals(viewMode))
		{
			switchToDesktopPane();
			return;
		}
		if (getApplicationPanel() != null)
		{
			switchToApplicationPanel();
		}
	}

	/**
	 * Switches into Desktop mode and decides, from the signed-in state, what happens to the
	 * database view there.
	 * <p>
	 * Signed in, the view has to keep showing as its own internal frame: every plugin tool switches
	 * into this mode to have somewhere to put its own window, and the database must not vanish when
	 * that happens (#132). Not signed in, the frame is being locked, and the view is taken off the
	 * desktop rather than left behind it.
	 * <p>
	 * The condition used to be {@code getApplicationPanel() != null}, which is not a state: the
	 * field is assigned once when a database is opened and never cleared, so it read true for both
	 * callers and locking kept the vault on screen (#237). What tells the two apart is the reason
	 * for the switch, and that is what {@code signedIn} carries.
	 * <p>
	 * The decision itself lives in {@link WorkspaceLockDecision}, where it can be unit tested and
	 * mutated - this method only wires its answer to the desktop (#252). The panel field appears in
	 * the call again, but not as the state it was mistaken for: it answers whether there is a view
	 * to show at all, and the decision hides the vault whenever the workspace is locked regardless
	 * of it.
	 */
	public void switchToDesktopPane()
	{
		replaceMainComponent(getDesktopPanePanel());
		instance.frameMode = FrameMode.DESKTOP_PANE;
		WorkspaceLockDecision decision = WorkspaceLockDecision
			.onSwitchToDesktopPane(getModelObject().isSignedIn(), getApplicationPanel() != null);
		if (WorkspaceLockDecision.SHOW_VAULT.equals(decision))
		{
			OpenDatabaseTreeFrameAction.ensureDatabaseTreeFrameOpen(instance);
		}
		else
		{
			OpenDatabaseTreeFrameAction.closeDatabaseTreeFrame(instance);
		}
	}

	public void switchToApplicationPanel()
	{
		replaceMainComponent(getApplicationPanel());
		instance.frameMode = FrameMode.APPLICATION_PANEL;
	}

	/**
	 * Closes the open vault: the model is emptied, the view is taken off the desktop and dropped,
	 * and the menu goes back to what is offered without a vault (#281).
	 * <p>
	 * Whether the pending changes were saved or discarded is decided BEFORE this is called - see
	 * {@link io.github.astrapi69.mystic.crypt.action.SaveBeforeCloseConfirmation} - so nothing here
	 * writes anything, and a caller whose user cancelled simply never gets this far.
	 * <p>
	 * The panel is dropped rather than kept, which is the difference between closing and locking:
	 * locking keeps it so unlocking can rebuild the view from it without decrypting the file again
	 * (#237). After closing there is nothing to rebuild, and a panel kept here is a decrypted vault
	 * kept in memory with no way left to reach it (#242).
	 */
	public void closeOpenVault()
	{
		// a dialog that waited behind the lock belongs to the vault that goes away now
		WindowsBehindTheLock.close();
		hideTheNoticesOfThePlugins();
		announceVaultClosing();
		VaultCloseSupport.closeVault(getModelObject());
		// a password copied out of the vault would otherwise still be pasteable after it is closed.
		// Locking has cleared the clipboard since #237; closing, the stronger of the two, did not
		// (#242). The clipboard is not part of the model, so it is cleared here rather than in
		// VaultCloseSupport, which stays free of anything that needs a display
		ClipboardExtensions.copyToClipboard("");
		OpenDatabaseTreeFrameAction.closeDatabaseTreeFrame(this);
		applicationPanel = null;
		// the generator is seeded from the vault's last id, so one kept across a close would hand
		// the next vault ids continuing the previous vault's sequence
		idGenerator = null;
		switchToDesktopPane();
		((DesktopMenu)getMenu()).onEnableByPublic();
	}

	/**
	 * Says, once the vault is on screen, that it opened read-only and which format version it needs
	 * (#402). Later, not now: the sign-in that led here is still finishing on this event, and a
	 * modal dialog in the middle of it would hold that up
	 */
	private void tellThatAReadOnlyVaultIsOpen()
	{
		ReadOnlyVault.reasonOf(getModelObject())
			.ifPresent(reason -> SwingUtilities.invokeLater(() -> showWhyItIsReadOnly(reason)));
	}

	/**
	 * Refuses a save of, or a change to, a read-only vault with the reason, before the caller does
	 * anything else. A save would drop from the file what reading it skipped (#402), or write a
	 * format this version does not write (#866); a change could only ever be discarded (#405). Save
	 * As retargets the open vault before it writes, and the tree's editors write into the model
	 * while they are open, so refusing any later than the first line is too late
	 *
	 * @return true if the open vault is read-only and the caller has to stop
	 */
	public boolean refusesBecauseTheVaultIsReadOnly()
	{
		Optional<String> reason = ReadOnlyVault.reasonOf(getModelObject());
		reason.ifPresent(this::showWhyItIsReadOnly);
		return reason.isPresent();
	}

	private void showWhyItIsReadOnly(final String reason)
	{
		OwnedDialogs.tell(this, reason,
			Messages.getString("dialog.read.only.newer.format.title", "Opened read-only"),
			JOptionPane.WARNING_MESSAGE);
	}

	/**
	 * Tells the plugins that keep entries in the vault that it is about to be locked or closed,
	 * while their entries are still there (#675)
	 */
	public void announceVaultClosing()
	{
		if (pluginVaultConnections != null)
		{
			pluginVaultConnections.vaultClosing();
		}
	}

	/**
	 * The entry actions of the started plugins, each with its plugin's id (#1120); empty before the
	 * plugins are loaded
	 *
	 * @return the actions, in the order of the started plugins
	 */
	public List<EntryActions.Offered> getEntryActions()
	{
		if (pluginManager == null)
		{
			return List.of();
		}
		List<EntryActions.Offered> offered = new ArrayList<>();
		for (PluginWrapper plugin : pluginManager.getStartedPlugins())
		{
			for (EntryActionContribution contribution : pluginManager
				.getExtensions(EntryActionContribution.class, plugin.getPluginId()))
			{
				offered.add(new EntryActions.Offered(contribution, plugin.getPluginId()));
			}
		}
		return offered;
	}

	/**
	 * Connects every started plugin that declares a {@link VaultAccessContribution}, each with an
	 * access bound to the marker in its own namespace (#675,
	 * docs/decisions/plugin-vault-access-2026-10-31.md), and every one that declares a
	 * {@link VaultKeyCryptContribution} with the encryption by the signed-in vault's key file,
	 * which never hands it the key (#678). A plugin that declares an
	 * {@link OpenPgpSignerContribution} is handed the signing of files (#1092), and one that
	 * declares an {@link OpenPgpKeyMaintenanceContribution} the making of OpenPGP keys (#642)
	 */
	private void connectVaultPlugins()
	{
		pluginVaultConnections = new PluginVaultConnections(
			new ModelVaultState(this::getModelObject, this::announceVaultChanged));
		for (PluginWrapper plugin : pluginManager.getStartedPlugins())
		{
			for (VaultAccessContribution contribution : pluginManager
				.getExtensions(VaultAccessContribution.class, plugin.getPluginId()))
			{
				pluginVaultConnections.connect(plugin.getPluginId(), contribution);
			}
			for (VaultKeyCryptContribution contribution : pluginManager
				.getExtensions(VaultKeyCryptContribution.class, plugin.getPluginId()))
			{
				PluginVaultConnections.connect(plugin.getPluginId(), contribution,
					new SignedInKeyCrypt(this::getModelObject));
			}
			for (OpenPgpSignerContribution contribution : pluginManager
				.getExtensions(OpenPgpSignerContribution.class, plugin.getPluginId()))
			{
				PluginVaultConnections.connect(plugin.getPluginId(), contribution,
					new SignerForPlugins());
			}
			for (OpenPgpKeyMaintenanceContribution contribution : pluginManager
				.getExtensions(OpenPgpKeyMaintenanceContribution.class, plugin.getPluginId()))
			{
				PluginVaultConnections.connect(plugin.getPluginId(), contribution,
					new KeyMaintenanceForPlugins());
			}
		}
	}

	/**
	 * Asks the plugins what they have to say without being asked, on a thread of its own, and shows
	 * it in the strip at the lower edge of this window, unless the workspace was locked meanwhile
	 * (#642)
	 */
	public void showTheNoticesOfThePlugins()
	{
		HostWindow hostWindow = new MainWindowForPlugins(this);
		Thread.ofVirtual().name("notices of the plugins").start(() -> {
			List<PluginNotice> notices = pluginNotices.askedOf(pluginsWithNotices(), hostWindow);
			SwingUtilities.invokeLater(() -> {
				if (getModelObject().isSignedIn())
				{
					noticeStrip.showNotices(notices);
				}
			});
		});
	}

	private List<PluginNotices.Source> pluginsWithNotices()
	{
		List<PluginNotices.Source> sources = new ArrayList<>();
		for (PluginWrapper plugin : pluginManager.getStartedPlugins())
		{
			for (PluginNoticeContribution contribution : pluginManager
				.getExtensions(PluginNoticeContribution.class, plugin.getPluginId()))
			{
				sources.add(new PluginNotices.Source(plugin.getPluginId(), contribution));
			}
		}
		return sources;
	}

	/** Takes the notices of the plugins away, when the workspace is locked or the vault closed */
	public void hideTheNoticesOfThePlugins()
	{
		noticeStrip.showNotices(List.of());
	}

	/**
	 * What the host does after a plugin wrote into the vault, as after an edit of its own: the
	 * vault can be saved, and the entries table shows what the vault now holds
	 */
	private void announceVaultChanged()
	{
		ApplicationEventBus.getSaveState().fireEvent(new EventObject<>(RenderMode.EDITABLE));
		// a plugin may write from a worker of its own, and the table belongs to the event thread
		if (SwingUtilities.isEventDispatchThread())
		{
			showWhatThePluginWrote();
			return;
		}
		SwingUtilities.invokeLater(this::showWhatThePluginWrote);
	}

	private void showWhatThePluginWrote()
	{
		// the vault can be closed between the write of a worker and this
		if (getApplicationPanel() != null)
		{
			getApplicationPanel().getSecretKeyTreeWithContentPanel().showEntriesOfTheSelectedNode();
		}
	}

	/**
	 * Routes the window's close button through the one ending path
	 */
	protected void onWindowClosing()
	{
		// Swing must not close this window on its own. The answer to the question decides whether
		// the application ends, and EXIT_ON_CLOSE would end it after the listener returns whatever
		// that answer was - which is how Cancel came to mean the same as No (#288)
		setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
		MysticCryptApplicationFrame.this.addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosing(WindowEvent windowEvent)
			{
				endTheApplication();
			}
		});
	}

	/**
	 * Ends the application for real: the ending path with the JVM's exit at its end. This is the
	 * only place in the application that reaches {@link System#exit(int)}, and a wiring test pins
	 * that the callers do not reach it any other way.
	 *
	 * @return {@code true} when the application is ending, {@code false} when the question was
	 *         cancelled
	 */
	public boolean endTheApplication()
	{
		return endTheApplication(() -> System.exit(0));
	}

	/**
	 * The one way the application ends: the save question, the vault closed and overwritten, then
	 * the exit. Every caller goes through here - the window's close button and File > Exit - so a
	 * third way of ending cannot skip a step the way File > Exit did.
	 * <p>
	 * File > Exit used to be a library action whose whole body was {@code System.exit(0)}: no
	 * question, so unsaved changes were gone (#386); no close, so the decrypted vault was left in
	 * memory for the JVM to release without overwriting (#387). The window button asked but did not
	 * close either. Measured on both, in the running application, with the entry's password array
	 * held across the ending: intact after each of them, zero-filled after this.
	 * <p>
	 * The exit is a parameter for one reason: a test cannot assert anything after
	 * {@code System.exit}, and the property this method has to hold - overwritten BEFORE the exit -
	 * is asserted by handing it an exit that does not end the JVM.
	 *
	 * @param exit
	 *            what ends the JVM once the vault is gone; {@code System.exit(0)} in the
	 *            application
	 * @return {@code true} when the application is ending, {@code false} when the question was
	 *         cancelled and nothing was touched
	 */
	public boolean endTheApplication(final Runnable exit)
	{
		// the question lives in SaveBeforeCloseConfirmation since #281: closing a vault, replacing
		// it and ending the application are three callers of one question. Cancel is the third
		// answer, and the only reason to offer three (#288)
		SaveBeforeCloseConfirmation.Choice choice = SaveBeforeCloseConfirmation.askAndApply(this,
			getModelObject());
		if (SaveBeforeCloseConfirmation.Choice.CANCELLED.equals(choice))
		{
			return false;
		}
		stopTheIdleLockWatchdog();
		stopTheClipboardClearWatchdog();
		stopPluginsQuietly();
		if (VaultCloseSupport.aVaultIsOpen(getModelObject()))
		{
			// the same close as the menu item's, not a wipe of its own: one path that overwrites,
			// so that what closing erases and what ending erases cannot drift apart (#242)
			closeOpenVault();
		}
		exit.run();
		return true;
	}

	/**
	 * Stops the idle watchdog and takes its listener off the shared toolkit, so a closed window's
	 * watchdog does not stay behind asking a disposed frame for its model
	 */
	private void stopTheIdleLockWatchdog()
	{
		if (idleLockWatchdog != null)
		{
			idleLockWatchdog.stop();
			idleLockWatchdog = null;
		}
	}

	/**
	 * Stops the clipboard-clear watchdog and wipes whatever it still had armed, so a closed
	 * window's watchdog does not stay behind holding a copy of a password nobody can act on any
	 * more
	 */
	private void stopTheClipboardClearWatchdog()
	{
		if (clipboardClearWatchdog != null)
		{
			clipboardClearWatchdog.stop();
			clipboardClearWatchdog = null;
		}
	}

	/**
	 * Stops all plugins, swallowing and logging any exception a plugin's {@code stop()} throws so a
	 * broken plugin cannot prevent the application window from closing
	 */
	private void stopPluginsQuietly()
	{
		if (pluginManager == null)
		{
			return;
		}
		// stop each plugin individually over a snapshot copy: pf4j's own stopPlugins() iterates the
		// started-plugins list while stopPlugin() removes from it, which throws a
		// ConcurrentModificationException once more than one plugin is started
		for (PluginWrapper startedPlugin : new ArrayList<>(pluginManager.getStartedPlugins()))
		{
			try
			{
				pluginManager.stopPlugin(startedPlugin.getPluginId());
			}
			catch (RuntimeException runtimeException)
			{
				log.log(Level.SEVERE, "Error while stopping plugin " + startedPlugin.getPluginId(),
					runtimeException);
			}
		}
	}
}
