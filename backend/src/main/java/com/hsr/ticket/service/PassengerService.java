package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.common.BizException;
import com.hsr.ticket.domain.Passenger;
import com.hsr.ticket.mapper.PassengerMapper;
import com.hsr.ticket.util.MaskUtil;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 常用乘车人服务。
 */
@Service
public class PassengerService {

    private final PassengerMapper passengerMapper;

    public PassengerService(PassengerMapper passengerMapper) {
        this.passengerMapper = passengerMapper;
    }

    /** 返回脱敏后的乘车人列表。 */
    public List<Passenger> list() {
        Long userId = AuthContext.requireUserId();
        List<Passenger> list = passengerMapper.findByUserId(userId);
        list.forEach(p -> {
            p.setIdCard(MaskUtil.idCard(p.getIdCard()));
            p.setPhone(MaskUtil.phone(p.getPhone()));
        });
        return list;
    }

    /** 内部使用：拿到未脱敏的乘车人。 */
    public Passenger findOwned(Long passengerId) {
        Passenger p = passengerMapper.findById(passengerId);
        if (p == null || !p.getUserId().equals(AuthContext.requireUserId())) {
            throw new BizException("乘车人不存在或不属于当前用户");
        }
        return p;
    }

    public Passenger create(Passenger p) {
        Long userId = AuthContext.requireUserId();
        if (p.getName() == null || p.getName().isBlank()) {
            throw new BizException("乘车人姓名不能为空");
        }
        if (p.getIdCard() == null || p.getIdCard().length() < 8) {
            throw new BizException("证件号不合法");
        }
        if (passengerMapper.findByUserAndIdCard(userId, p.getIdCard()) != null) {
            throw new BizException("该证件号已存在");
        }
        p.setUserId(userId);
        p.setPassengerType(p.getPassengerType() == null ? "ADULT" : p.getPassengerType());
        passengerMapper.insert(p);
        return p;
    }

    public Passenger update(Long id, Passenger p) {
        Long userId = AuthContext.requireUserId();
        Passenger exist = passengerMapper.findById(id);
        if (exist == null || !exist.getUserId().equals(userId)) {
            throw new BizException("乘车人不存在或不属于当前用户");
        }
        p.setId(id);
        p.setUserId(userId);
        if (p.getPassengerType() == null) {
            p.setPassengerType(exist.getPassengerType());
        }
        passengerMapper.update(p);
        return passengerMapper.findById(id);
    }

    public void delete(Long id) {
        Long userId = AuthContext.requireUserId();
        int rows = passengerMapper.delete(id, userId);
        if (rows == 0) {
            throw new BizException("乘车人不存在或不属于当前用户");
        }
    }
}