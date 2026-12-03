package com.aec.amazon.adv.common.pojo;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Id;

import com.aec.amazon.adv.utils.UUIDUtil;


public class BaseObject  implements Serializable{
	/**
	 * 
	 */
	private static final long serialVersionUID = 6237251660442372146L;
	
	@Id
    @Column(name = "id")
	protected String id;
 
	public String getId() {
		if (null == id) {
			id=UUIDUtil.getUUIDshort();
		}
			//id = UUID.randomUUID().toString();

		return id;
	}

	public Boolean HasId() {
		return id != null ? true : false;
	}

	public void setId(String id) {
		this.id = id == null ? null : id.trim();
	}
}
