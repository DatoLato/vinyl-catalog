package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import github.datolato.vinylcrm.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Регистрация и вход. Пароли — только BCrypt, токены — JWT. */
@Service
public class AuthService {

    private final UserRepository users;
    private final CopyRepository copies;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, CopyRepository copies,
                       PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.copies = copies;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    /**
     * Регистрация: валидируем логин и пароль, хэшируем пароль.
     * Существующие копии без владельца (добавленные до авторизации)
     * переходят первому зарегистрированному пользователю.
     */
    @Transactional
    public User register(String username, String password) {
        String name = username == null ? "" : username.trim();
        if (!name.matches("[A-Za-z0-9_.-]{3,32}")) {
            throw new Exceptions.BadRequest(
                    "username: 3–32 символа, латиница, цифры и _ . -");
        }
        if (password == null || password.length() < 8) {
            throw new Exceptions.BadRequest("password: минимум 8 символов");
        }
        if (users.existsByUsername(name)) {
            throw new Exceptions.BadRequest("username уже занят");
        }
        User user = new User();
        user.setUsername(name);
        user.setPasswordHash(encoder.encode(password));
        User saved = users.saveAndFlush(user);
        copies.adoptOrphans(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public boolean isPublic(Long userId) {
        return users.findById(userId)
                .map(User::isPublic)
                .orElse(false);
    }

    /** Переключение публичности своей полки. */
    @Transactional
    public User setPublic(Long userId, boolean isPublic) {
        User user = users.findById(userId)
                .orElseThrow(() -> new Exceptions.Unauthorized("пользователь не найден"));
        user.setPublic(isPublic);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public User login(String username, String password) {
        String name = username == null ? "" : username.trim();
        User user = users.findByUsername(name)
                .orElseThrow(() -> new Exceptions.Unauthorized("неверный логин или пароль"));
        if (!encoder.matches(password, user.getPasswordHash())) {
            throw new Exceptions.Unauthorized("неверный логин или пароль");
        }
        return user;
    }

    public String issueToken(User user) {
        return jwt.issue(user);
    }
}
