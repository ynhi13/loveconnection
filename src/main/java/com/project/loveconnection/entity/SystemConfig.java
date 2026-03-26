package com.project.loveconnection.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "system_configs")
public class SystemConfig {
	@Id
	@Column(name = "config_key")
	private String configKey; 

	@Column(name = "config_value")
	private String configValue; 

	private String description;

	public SystemConfig() {
	}

	public SystemConfig(String key, String value, String desc) {
		this.configKey = key;
		this.configValue = value;
		this.description = desc;
	}

	public String getConfigKey() {
		return configKey;
	}

	public void setConfigKey(String configKey) {
		this.configKey = configKey;
	}

	public String getConfigValue() {
		return configValue;
	}

	public void setConfigValue(String configValue) {
		this.configValue = configValue;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

}