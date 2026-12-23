package com.resolve360.service;

import com.resolve360.model.Staff;
import java.util.List;

public interface StaffService {

    Staff createStaff(Staff staff);

    Staff getStaffById(Long id);

    List<Staff> getAllStaff();

    Staff updateStaff(Long id, Staff staff);

    void deleteStaff(Long id);
}