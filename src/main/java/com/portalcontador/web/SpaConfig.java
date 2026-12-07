package com.portalcontador.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * O frontend React é servido pelo próprio Spring (arquivos em static/). As rotas da tela, quando abertas
 * direto no navegador ou recarregadas, devolvem o index.html, e o React Router cuida do resto.
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    /** Mantenha em sincronia com as rotas de frontend/src/App.tsx. */
    static final String[] ROTAS = {"/login", "/sql", "/linha-do-tempo", "/legislacao", "/legislacao/*"};

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String rota : ROTAS) {
            registry.addViewController(rota).setViewName("forward:/index.html");
        }
    }
}
