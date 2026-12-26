package com.soft.ecommerce.service.impl;

import com.soft.ecommerce.exception.ResourceNotFoundException;
import com.soft.ecommerce.model.Address;
import com.soft.ecommerce.model.User;
import com.soft.ecommerce.payload.AddressDTO;
import com.soft.ecommerce.repository.AddressRepository;
import com.soft.ecommerce.repository.UserRepository;
import com.soft.ecommerce.utils.AuthUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceImplTest {

    @Mock
    private AddressRepository addressRepository;

    @Spy
    private ModelMapper modelMapper = new ModelMapper();

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthUtil authUtil;

    @InjectMocks
    private AddressServiceImpl addressService;

    private User buildUser() {
        return User.builder().id(1L).username("carlos").email("carlos@demo.pe").addresses(new ArrayList<>()).build();
    }

    private AddressDTO buildAddressDto() {
        return new AddressDTO(null, "Av. Pardo 100", "Edificio Azul", "Lima", "Lima", "PE", "15074");
    }

    @Test
    void addAddress_shouldAttachToLoggedInUserAndSave() {
        User user = buildUser();
        AddressDTO dto = buildAddressDto();

        when(authUtil.loggedInUser()).thenReturn(user);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            a.setId(5L);
            return a;
        });

        AddressDTO result = addressService.addAddress(dto);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(user.getAddresses()).hasSize(1);
        assertThat(user.getAddresses().get(0).getUser()).isSameAs(user);
        verify(addressRepository).save(any(Address.class));
    }

    @Test
    void findAllUserAddresses_shouldMapOnlyLoggedInUsersAddresses() {
        User user = buildUser();
        Address a1 = Address.builder().id(1L).city("Lima").country("PE").street("S1").buildingName("B1").state("Lima").pincode("15001").user(user).build();
        user.getAddresses().add(a1);

        when(authUtil.loggedInUser()).thenReturn(user);

        List<AddressDTO> result = addressService.findAllUserAddresses();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCity()).isEqualTo("Lima");
    }

    @Test
    void findAddressById_whenNotFound_shouldThrowResourceNotFoundException() {
        when(addressRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.findAddressByAdressId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateAddress_whenExists_shouldUpdateFieldsAndSyncUserList() {
        User user = buildUser();
        Address existing = Address.builder().id(3L).city("Cusco").state("Cusco").country("PE").street("Old").pincode("08001").buildingName("Old B").user(user).build();
        user.getAddresses().add(existing);

        AddressDTO changes = new AddressDTO(null, "Av. Sol 200", "Condominio Inti", "Arequipa", "Arequipa", "PE", "04001");

        when(addressRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressDTO result = addressService.updateAddress(3L, changes);

        assertThat(result.getCity()).isEqualTo("Arequipa");
        assertThat(result.getStreet()).isEqualTo("Av. Sol 200");
        assertThat(user.getAddresses()).hasSize(1);
        verify(userRepository).save(user);
    }

    @Test
    void deleteAddress_whenExists_shouldRemoveFromUserAndDelete() {
        User user = buildUser();
        Address existing = Address.builder().id(4L).city("Trujillo").user(user).build();
        user.getAddresses().add(existing);

        when(addressRepository.findById(4L)).thenReturn(Optional.of(existing));

        String result = addressService.deleteAddress(4L);

        assertThat(result).contains("4");
        assertThat(user.getAddresses()).isEmpty();
        verify(userRepository).save(user);
        verify(addressRepository).delete(existing);
    }

    @Test
    void deleteAddress_whenNotFound_shouldThrowResourceNotFoundException() {
        when(addressRepository.findById(88L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.deleteAddress(88L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
