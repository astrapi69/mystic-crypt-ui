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


import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Accessors(fluent = true)
public enum MenuId
{


	/**
	 * The id for open the mystic crypt database menu
	 */
	OPEN_DATABASE(MenuId.OPEN_DATABASE_KEY),

	/**
	 * The id for opening an existing database FILE - the way back into a vault from the state with
	 * none open (#266). Not {@link #OPEN_DATABASE}, which re-shows a vault that is already open
	 */
	OPEN_DATABASE_FILE(MenuId.OPEN_DATABASE_FILE_KEY),

	/**
	 * The id for closing the open database (#281)
	 */
	CLOSE_DATABASE(MenuId.CLOSE_DATABASE_KEY),


	/**
	 * The id for create a new mystic crypt database menu item of the File menu, the same action as
	 * the toolbar button {@link #NEW_DATABASE_TOOL_BAR}
	 */
	NEW_DATABASE(MenuId.NEW_DATABASE_KEY),

	/**
	 * The id for create a new mystic crypt database toolbar menu
	 */
	NEW_DATABASE_TOOL_BAR(MenuId.NEW_DATABASE_TOOL_BAR_KEY),

	/**
	 * The id for 'search' the application file toolbar menu
	 */
	SEARCH_TOOL_BAR(MenuId.SEARCH_TOOL_BAR_KEY),


	/**
	 * The id for 'lock' the workspace dialog menu
	 */
	SAVE_APPLICATION_FILE_TOOL_BAR(MenuId.SAVE_APPLICATION_FILE_TOOL_BAR_KEY),

	/**
	 * The id for the secret key menu
	 */
	SECRET_KEY(MenuId.SECRET_KEY_KEY),


	/**
	 * The id for open a private key menu
	 */
	OPEN_PRIVATE_KEY(MenuId.OPEN_PRIVATE_KEY_KEY),


	/**
	 * The id for save the application file dialog menu
	 */
	SAVE_APPLICATION_FILE(MenuId.SAVE_APPLICATION_FILE_KEY),

	/**
	 * The id for 'save as' the application file dialog menu
	 */
	SAVE_AS_APPLICATION_FILE(MenuId.SAVE_AS_APPLICATION_FILE_KEY),

	/**
	 * The id for 'search' the application file dialog menu
	 */
	SEARCH(MenuId.SEARCH_KEY),

	/**
	 * The id for 'lock' the workspace dialog menu
	 */
	LOCK_WORKSPACE(MenuId.LOCK_WORKSPACE_KEY),


	/**
	 * The id for the plugins menu
	 */
	PLUGINS(MenuId.PLUGINS_KEY),

	/**
	 * The id for the import from KeePass menu
	 */
	IMPORT_KEEPASS(MenuId.IMPORT_KEEPASS_KEY),

	/**
	 * The id for the export to KeePass menu
	 */
	EXPORT_KEEPASS(MenuId.EXPORT_KEEPASS_KEY),

	/**
	 * The id for the settings menu
	 */
	SETTINGS(MenuId.SETTINGS_KEY),

	/**
	 * The id for the View menu, which reorganizeMenus builds and which held this key as a literal
	 * until the public menu list needed to name it (#232)
	 */
	VIEW(MenuId.VIEW_KEY),

	/**
	 * The id for the Window submenu of the View menu
	 */
	VIEW_WINDOW(MenuId.VIEW_WINDOW_KEY),

	/**
	 * The id for the Maximize item of the Window submenu
	 */
	VIEW_WINDOW_MAXIMIZE(MenuId.VIEW_WINDOW_MAXIMIZE_KEY),

	/**
	 * The id for the Minimize item of the Window submenu
	 */
	VIEW_WINDOW_MINIMIZE(MenuId.VIEW_WINDOW_MINIMIZE_KEY),

	/**
	 * The id for the Restore item of the Window submenu
	 */
	VIEW_WINDOW_RESTORE(MenuId.VIEW_WINDOW_RESTORE_KEY),

	/**
	 * The id for the "Move to Screen" submenu of the Window submenu. Its items are as many as there
	 * are screens, so they have no id here: each is named after this one and its number
	 */
	VIEW_WINDOW_MOVE_TO_SCREEN(MenuId.VIEW_WINDOW_MOVE_TO_SCREEN_KEY);

	public static final String SAVE_APPLICATION_FILE_KEY = "global.menu.file.save";
	public static final String SAVE_AS_APPLICATION_FILE_KEY = "global.menu.file.save.as";
	public static final String OPEN_DATABASE_KEY = "global.menu.file.open.database";
	public static final String OPEN_DATABASE_FILE_KEY = "global.menu.file.open.database.file";
	public static final String CLOSE_DATABASE_KEY = "global.menu.file.close.database";
	public static final String SECRET_KEY_KEY = "global.menu.file.secret.key";
	public static final String OPEN_PRIVATE_KEY_KEY = "global.menu.file.secret.key.open.private.key";
	public static final String TOGGLE_FULLSCREEN_KEY = "global.menu.file.toggle.fullscreen";
	public static final String SEARCH_KEY = "global.menu.file.search.database";
	public static final String LOCK_WORKSPACE_KEY = "global.menu.file.lock.workspace";
	public static final String EXIT_KEY = "global.menu.file.exit";
	public static final String IMPORT_KEEPASS_KEY = "global.menu.file.import.keepass";
	public static final String EXPORT_KEEPASS_KEY = "global.menu.file.export.keepass";
	public static final String SETTINGS_KEY = "global.menu.file.settings";
	public static final String VIEW_KEY = "global.menu.view";
	public static final String VIEW_WINDOW_KEY = "global.menu.view.window";
	public static final String VIEW_WINDOW_MAXIMIZE_KEY = "global.menu.view.window.maximize";
	public static final String VIEW_WINDOW_MINIMIZE_KEY = "global.menu.view.window.minimize";
	public static final String VIEW_WINDOW_RESTORE_KEY = "global.menu.view.window.restore";
	public static final String VIEW_WINDOW_MOVE_TO_SCREEN_KEY = "global.menu.view.window.move.to.screen";


	public static final String NEW_DATABASE_KEY = "global.menu.file.new.database";
	public static final String NEW_DATABASE_TOOL_BAR_KEY = "global.toolbar.menu.file.new.database";
	public static final String SAVE_APPLICATION_FILE_TOOL_BAR_KEY = "global.toolbar.menu.file.save";
	public static final String SEARCH_TOOL_BAR_KEY = "global.toolbar.menu.file.search.database";

	public static final String PLUGINS_KEY = "global.menu.plugins";

	/** the properties key from the current menu */
	String propertiesKey;

	MenuId(final String propertiesKey)
	{
		this.propertiesKey = propertiesKey;
	}


}
