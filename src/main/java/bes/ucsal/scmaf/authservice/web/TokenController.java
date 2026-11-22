package bes.ucsal.scmaf.authservice.web;


import bes.ucsal.scmaf.authservice.dto.IntrospeccaoRequest;
import bes.ucsal.scmaf.authservice.dto.IntrospeccaoResponse;
import bes.ucsal.scmaf.authservice.dto.TokenRequest;
import bes.ucsal.scmaf.authservice.dto.TokenResponse;
import bes.ucsal.scmaf.authservice.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/tokens")
public class TokenController {

    private final TokenService service;

    public TokenController(TokenService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse emitir(@Valid @RequestBody TokenRequest pedido) {
        return service.emitir(pedido);
    }

    @PostMapping("/introspeccao")
    public IntrospeccaoResponse introspectar(@Valid @RequestBody IntrospeccaoRequest pedido) {
        return service.introspectar(pedido.token());
    }

}
