package com.hsr.ticket.mapper;

import com.hsr.ticket.domain.PricingRule;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface PricingRuleMapper {

    @Select("SELECT * FROM pricing_rule ORDER BY priority DESC, id")
    List<PricingRule> findAll();

    @Select("SELECT * FROM pricing_rule WHERE enabled = 1 ORDER BY priority DESC, id")
    List<PricingRule> findEnabled();

    @Insert("""
            INSERT INTO pricing_rule (rule_name, days_min, days_max, hour_min, hour_max,
                                      discount, priority, enabled)
            VALUES (#{ruleName}, #{daysMin}, #{daysMax}, #{hourMin}, #{hourMax},
                    #{discount}, #{priority}, #{enabled})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PricingRule rule);

    @Update("""
            UPDATE pricing_rule SET rule_name=#{ruleName}, days_min=#{daysMin}, days_max=#{daysMax},
                   hour_min=#{hourMin}, hour_max=#{hourMax}, discount=#{discount},
                   priority=#{priority}, enabled=#{enabled}
            WHERE id=#{id}
            """)
    int update(PricingRule rule);

    @Delete("DELETE FROM pricing_rule WHERE id = #{id}")
    int delete(Long id);
}