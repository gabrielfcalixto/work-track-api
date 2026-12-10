package br.com.gfctech.project_manager.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.dto.ClientDTO;
import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.exceptions.ResourceNotFoundException;
import br.com.gfctech.project_manager.repository.ClientRepository;
import br.com.gfctech.project_manager.repository.ProjectRepository;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final ProjectRepository projectRepository;

    public ClientService(ClientRepository clientRepository, ProjectRepository projectRepository) {
        this.clientRepository = clientRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional(readOnly = true)
    public List<ClientDTO> getAllClients() {
        return clientRepository.findAll().stream().map(ClientDTO::new).toList();
    }

    @Transactional(readOnly = true)
    public ClientDTO getClientById(Long id) {
        return new ClientDTO(find(id));
    }

    @Transactional
    @Audited(action = "CLIENTE_CRIADO", entity = "CLIENTE")
    public ClientDTO addClient(ClientDTO dto) {
        ClientEntity client = new ClientEntity();
        apply(dto, client);
        return new ClientDTO(clientRepository.save(client));
    }

    @Transactional
    @Audited(action = "CLIENTE_ATUALIZADO", entity = "CLIENTE")
    public ClientDTO updateClient(Long id, ClientDTO dto) {
        ClientEntity client = find(id);
        apply(dto, client);
        return new ClientDTO(client);
    }

    @Transactional
    @Audited(action = "CLIENTE_REMOVIDO", entity = "CLIENTE")
    public void deleteClient(Long id) {
        if (projectRepository.existsByClientId(id)) {
            throw new BusinessException("Cliente tem projetos vinculados e não pode ser removido.");
        }
        clientRepository.delete(find(id));
    }

    private void apply(ClientDTO dto, ClientEntity client) {
        String cnpj = Documentos.somenteDigitos(dto.getCnpj());
        String cpf = Documentos.somenteDigitos(dto.getCpf());
        if (cnpj == null && cpf == null) {
            throw new BusinessException("Informe o CNPJ ou o CPF do cliente. A NFS-e precisa de um dos dois.");
        }
        if (cnpj != null && !Documentos.cnpjValido(cnpj)) {
            throw new BusinessException("CNPJ inválido.");
        }
        if (cpf != null && !Documentos.cpfValido(cpf)) {
            throw new BusinessException("CPF inválido.");
        }
        client.setName(dto.getName());
        client.setCnpj(cnpj);
        client.setCpf(cpf);
        client.setRazaoSocial(dto.getRazaoSocial());
        client.setEmail(dto.getEmail());
        client.setPhone(dto.getPhone());
        client.setAddress(dto.getAddress());
    }

    private ClientEntity find(Long id) {
        return clientRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("Cliente", id));
    }
}
