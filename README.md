# 👁️ Third Eye - The Secure Password Manager

> "There are only two hard things in Computer Science: cache invalidation, naming things, and remembering that one password you created while sleep-deprived at 3 AM."

Third Eye is a local-first, zero-knowledge password manager built in Java. It’s designed to keep your secrets so safe that even *you* might forget where you put them (just kidding, please don't forget your master password).

---

## 🚀 Features

*   **🔒 AES-256-GCM Encryption**: Stronger than your coffee. We use PBKDF2 with enough salt to make a pretzel jealous.
*   **🧩 Password Generator**: Creates strings like `j#kL9!2$mN` so you don't have to keep using `password123`. 
*   **🕵️ Breach Scanner**: A "How Screwed Am I?" checker that cross-references your emails with known Pwned lists.
*   **📂 Vault Management**: Organize your secrets like a pro. Or just shove them all in one vault and hope for the best.
*   **💻 Modern JavaFX UI**: Because command-line tools are so 1999. It even has a dark mode, because we're not monsters.

---

## 🛠️ Tech Stack

*   **Language**: Java (The coffee, the island, the language that refuses to die).
*   **UI Framework**: JavaFX (Making 2D rectangles look like a modern app).
*   **Encryption**: JCE (Java Cryptography Extension). Because writing your own crypto is how you get hired by nobody.
*   **Build Tool**: Maven (The thing that downloads half the internet when you just want to add one library).

---

## ⚙️ Installation (Or "How to get this code to work on your machine too")

1.  **Clone the Repo**:
    ```bash
    git clone https://github.com/yourusername/third-eye.git
    ```
2.  **Navigate to the directory**:
    ```bash
    cd third-eye
    ```
3.  **Build with Maven**:
    ```bash
    mvn clean install
    ```
4.  **Run the App**:
    ```bash
    mvn javafx:run
    ```

---

## 🤔 FAQ

**Q: Is it secure?**
A: As secure as a local app can be. We don't store your master password. If you lose it, your data is gone. Poof. Reduced to atoms.

**Q: Why "Third Eye"?**
A: Because naming it "PasswordManagerFinal_v2_REALLY_FINAL.jar" was too long.

**Q: Does it work on Mac/Linux?**
A: It should. If it doesn't, it’s a "feature" called "Platform-Specific Exclusivity."

---

## 🤝 Contributing

Found a bug? 🐛 
1. Open an Issue.
2. Don't just say "It doesn't work." 
3. Provide logs, context, and maybe your favorite meme.

*Warning: Code reviews may contain traces of sarcasm and logic.*

---

## 📜 License

MIT License. Do whatever you want, just don't blame me when your cat deletes your database.

---

*(Made with ❤️ and way too much caffeine.)*
