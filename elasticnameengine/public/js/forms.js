(function ($) {

    function actions(input) {

        var prefix = $(input).attr('data-prepend');

        if (prefix !== undefined && prefix !== '') {
            var prefixForRegexp = prefix.replace(/\+/g, '\\+');

            $(input).change(function () {
                var currentValue = $(this).val();

                if (!new RegExp('^\\+').test($(input).val())) {
                    $(input).val(prefix + currentValue.replace(/\s+/g, ''));
                }
            });
        }
    }

    function validate(form) {

        var valid = true;

        form.find('input, select, textarea').each(function (idx, input) {
            if (!input.checkValidity()) {

                var errorElement = $('#' + input.name + '_error');
                if (input.validity.tooShort) errorElement = $('#' + input.name + '_tooshorterror');
                input.focus();

                errorElement.fadeIn('slow');

                setTimeout(
                    function () {
                       errorElement.fadeOut('slow');
                    },
                    8000
                );

                valid = false;
                return false;
            }
        });

        return valid;
    }


    $.fn.form = function (buttonID) {

        this.find('input, select, textarea').each(function (idx, input) {
            actions(input);
            $('#' + input.name + '_error').hide();
            $('#' + input.name + '_tooshorterror').hide();
        });

        var form = this;

        $(buttonID).click(function (event) {
            event.preventDefault();

            if (validate(form)) {
                form.submit();
            }
        });
    }

}(jQuery));
