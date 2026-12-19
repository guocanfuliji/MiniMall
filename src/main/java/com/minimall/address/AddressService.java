package com.minimall.address;

import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AddressService {

    private final AddressRepository addressRepository;

    public AddressService(AddressRepository addressRepository) {
        this.addressRepository = addressRepository;
    }

    public List<Address> list(long userId) {
        return addressRepository.findByUser(userId);
    }

    @Transactional
    public Address create(long userId, AddressRequest request) {
        boolean makeDefault = Boolean.TRUE.equals(request.defaulted())
                || addressRepository.findByUser(userId).isEmpty();
        if (makeDefault) {
            addressRepository.clearDefault(userId);
        }
        long id = addressRepository.insert(userId, request.receiver().trim(), request.phone().trim(),
                request.detail().trim(), makeDefault);
        return get(userId, id);
    }

    @Transactional
    public Address update(long userId, long id, AddressRequest request) {
        get(userId, id);
        boolean makeDefault = Boolean.TRUE.equals(request.defaulted());
        if (makeDefault) {
            addressRepository.clearDefault(userId);
        }
        addressRepository.update(id, userId, request.receiver().trim(), request.phone().trim(),
                request.detail().trim(), makeDefault);
        ensureDefaultExists(userId);
        return get(userId, id);
    }

    @Transactional
    public void delete(long userId, long id) {
        if (addressRepository.delete(id, userId) == 0) {
            throw new BizException(ErrorCode.ADDRESS_NOT_FOUND);
        }
        ensureDefaultExists(userId);
    }

    public Address get(long userId, long id) {
        return addressRepository.findByIdAndUser(id, userId)
                .orElseThrow(() -> new BizException(ErrorCode.ADDRESS_NOT_FOUND));
    }

    /**
     * 每个用户至少保留一个默认地址：删掉/取消了默认地址时，自动把最新的一条设为默认。
     */
    private void ensureDefaultExists(long userId) {
        List<Address> addresses = addressRepository.findByUser(userId);
        if (!addresses.isEmpty() && addresses.stream().noneMatch(Address::defaulted)) {
            addressRepository.markDefault(addresses.get(0).id(), userId);
        }
    }
}
