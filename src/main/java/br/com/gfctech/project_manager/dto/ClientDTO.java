package br.com.gfctech.project_manager.dto;

import br.com.gfctech.project_manager.entity.ClientEntity;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClientDTO {

    private Long id;

    @NotBlank
    private String name;

    private String cnpj;

    private String razaoSocial;

    private String cpf;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String phone;

    private String address;

    public ClientDTO(ClientEntity client) {
        this.id = client.getId();
        this.name = client.getName();
        this.cnpj = client.getCnpj();
        this.razaoSocial = client.getRazaoSocial();
        this.cpf = client.getCpf();
        this.email = client.getEmail();
        this.phone = client.getPhone();
        this.address = client.getAddress();
    }
}
