package cn.nitrowater.waterapi.domain.shared.common;

/**
 * Kernel built-in plugin messages, loaded from <b>default</b> locale resource
 * ({@code default/{locale}.properties}) inside the jar.
 *
 * <p><b>zh</b> properties file getBoolean the baseline of these keys,
 * en properties file getBoolean outdated currently.</p>
 */
public enum KernelMessage implements MessageTemplate {
	INCORRECT_COMMAND_ARGUMENTS_MESSAGE("incorrect-command-arguments-message"),
	INCORRECT_CONFIG_FILE_MESSAGE("incorrect-config-file-message"),
	CONFIG_RELOAD_COMPLETED_MESSAGE("config-reload-completed-message"),
	CONFIG_FILE_RELOAD_MESSAGE("config-file-reload-message"),
	CONFIG_FILE_RELOAD_ERROR_MESSAGE("config-reload-failed"),
	UNKNOWN_COMMAND_MESSAGE("unknown-command-message"),
	COMMAND_NOT_FOUND_MESSAGE("command-not-found-message"),
	FAIL_FIND_LOCAL_MESSAGE("fail-find-local-message"),
	SUCCESSFULLY_LOAD_LOCAL_MESSAGE("successfully-load-local-message"),
	NO_PERMISSION_MESSAGE("no-permission-message"),
	NEW_VERSION_INFO_DOWNLOAD_MESSAGE("new-version-info-download-message"),
	UPDATE_CONFIG_FILE_OUT_DATE("update.config-file.out-date"),
	UPDATE_CONFIG_FILE_INCOMPATIBLE_VERSION("update.config-file.incompatible-version"),
	UPDATE_NEW_VERSION_INFO_MESSAGE("update.new-version-info"),
	UPDATE_ERROR_CHECK_UPDATE_MESSAGE("update.error-check-update"),
	UPDATE_NO_DOWNLOADABLE_FILE("update.no-downloadable-file"),
	UPDATE_ERROR_DOWNLOAD_MESSAGE("update.error-download-message"),
	SUCCESSFULLY_DOWNLOAD_MESSAGE("update.successfully-download-message"),
	UPDATE_NEW_VERSION_DOWNLOAD_MESSAGE("update.new-version-download-message"),
	UPDATE_NEW_VERSION_ALREADY_DOWNLOADED_MESSAGE("update.new-version-already-downloaded-message"),
	ILLEGAL_ARG_RAW_MESSAGE("illegal-arg-raw-message"),
	ILLEGAL_ARG_MESSAGE("illegal-arg-message"),
	TEMPLATE_SHOW_MESSAGE("template-show-message"),
	LINK_DATABASE_FAILURE("link-database-failure"),
	ONLY_IN_GAME_MESSAGE("only-in-game-message"),
	ONLY_IN_CONSOLE_MESSAGE("only-in-console-message"),
	INIT_CONFIG_FILES_LOAD_MESSAGE("init.config-files-load-message"),
	ERROR_CONNECT_DATABASE_MESSAGE("error-connect-database-message"),
	INVALID_TYPE_MESSAGE("invalid-type-message"),
	INIT_PLUGIN_DISABLE_MESSAGE("init.plugin-disable-message"),
	SUCCESSFULLY_ENABLE_MESSAGE("init.successfully-enable-message"),
	NO_API_SUPPORT_MESSAGE("no-api-support-message"),
	CANT_LOAD_MESSAGE("cant-load-message"),
	SUCCESS_CONNECT_DATABASE_MESSAGE("success-connect-database-message"),
	PLUGIN_MESSAGE_CHANGED("plugin-message-changed"),
	ERROR_RELOAD_MESSAGE("error-reload-message"),
	CONFIG_FILE_CREATE_ERROR("config-file.create-error"),
	CONFIG_FILE_LOAD_ERROR("config-file.load-error"),
	CONFIG_FILE_UPDATE_ERROR_MESSAGE("config-update-failed"),
	CONFIG_UPDATE_HEADER_TITLE("config-update-header.title"),
	CONFIG_UPDATE_HEADER_TIME("config-update-header.time"),
	CONFIG_UPDATE_HEADER_FILE("config-update-header.file"),
	CONFIG_UPDATE_HEADER_NOTE("config-update-header.note"),
	CONFIG_UPDATE_HEADER_BACKUP("config-update-header.backup"),
	CONFIG_UPDATE_COMPLETED_MESSAGE("config-update-completed-message"),
	CONFIG_UPDATE_NONE_MESSAGE("config-update-none-message"),
	CONFIG_FILE_UPDATE_MESSAGE("config-file-update-message"),
	CONFIG_DIFF_HEADER("config-diff.header"),
	CONFIG_DIFF_ADDED("config-diff.added"),
	CONFIG_DIFF_CHANGED("config-diff.changed"),
	CONFIG_DIFF_REMOVED("config-diff.removed"),
	CONFIG_DIFF_NONE("config-diff.none"),
	CONFIG_COMMAND_USAGE("config-command-usage"),
	CONFIG_MIGRATE_NONE("config-migrate.none"),
	CONFIG_MIGRATE_NONE_WITH_MISSING("config-migrate.none-with-missing"),
	CONFIG_MIGRATE_DRY_RUN("config-migrate.dry-run"),
	CONFIG_MIGRATE_APPLIED("config-migrate.applied"),
	CONFIG_MIGRATE_FAILED("config-migrate.failed"),
	CONFIG_CONTENT_MISSING("config-content.missing"),
	CONFIG_ATTENTION_HEADER("config.attention-header"),
	CONFIG_VERSION_OUTDATED("config.version-outdated"),
	CONFIG_VERSION_INCOMPATIBLE("config.version-incompatible"),
	CONFIG_MISSING_KEYS("config.missing-keys"),
	CONFIG_SCHEMA_VIOLATIONS("config.schema-violations"),
	CONFIG_MIGRATION_PENDING("config.migration-pending"),
	CONFIG_UPGRADE_NEEDED("config.upgrade-needed"),
	CONFIG_UPGRADE_MISSING_KEYS("config.upgrade-missing-keys"),
	CONFIG_UPGRADE_MIGRATION("config.upgrade-migration"),
	CONFIG_OK("config.ok"),
	CONFIG_SCHEMA_HEADER("config-schema.header"),
	CONFIG_SCHEMA_MISSING_KEY("config-schema-missing-key-message"),
	CONFIG_SCHEMA_WRONG_TYPE("config-schema-wrong-type-message"),
	PLUGIN_RELOAD_COMPLETED_MESSAGE("plugin-reload-completed-message"),;

	private final String key;

	KernelMessage(String key){
		this.key = key;
	}

	/**
	 * Get the raw message key which maps to <b>default</b> locale properties
	 * @return message key
	 */
	public String getKey(){
		return this.key;
	}
}
