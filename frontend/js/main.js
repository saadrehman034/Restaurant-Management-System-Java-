fetch('/api/users')
  .then(res => res.json())
  .then(data => {
    const list = document.getElementById('user-list');
    data.forEach(user => {
      const li = document.createElement('li');
      li.textContent = user.name;
      list.appendChild(li);
    });
  });
