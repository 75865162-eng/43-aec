package com.aec.amazon.adv.report.pojo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.aec.amazon.adv.common.pojo.BaseObject;
import com.aec.amazon.adv.utils.EmojiFilterUtils;


@Entity
@Table(name="t_amz_adv_rpt_query")
public class AmzAdvRptQuery extends BaseObject{

	/**
	 * 
	 */
	private static final long serialVersionUID = 2335373910306161623L;
	@Column(name="query")
    private String query;

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
    	query=EmojiFilterUtils.filterEmoji(query);
        this.query = query;
    }
}